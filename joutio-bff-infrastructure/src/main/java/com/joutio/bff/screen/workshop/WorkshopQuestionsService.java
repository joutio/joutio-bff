package com.joutio.bff.screen.workshop;

import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.query.ReportedQuestion;
import com.joutio.theme.domain.query.WorkshopQuestion;
import com.joutio.theme.domain.query.WorkshopTopic;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Lit les questions de l'atelier : la liste, l'éditeur et la modération. Theme restreint aux questions que le lecteur
 * voit et juge ce qu'il peut en faire ; l'écran traduit les paramètres en recherche et choisit la langue.
 */
@Service
public class WorkshopQuestionsService {

    private final TopicReads topics;
    private final PlayerReads players;

    public WorkshopQuestionsService(TopicReads topics, PlayerReads players) {
        this.topics = topics;
        this.players = players;
    }

    public CompletableFuture<WorkshopQuestionsScreen> questions(UserIdentifier playerId, String topicId,
                                                                WorkshopQuestionsScreenRequest request) {
        CompletableFuture<WorkshopTopic> workshop = topics.workshopTopic(topicId, playerId);
        CompletableFuture<PlayerSettings> settings = players.settings(playerId);
        CompletableFuture<SearchResponse<WorkshopQuestion>> page = topics.editorQuestions(topicId, playerId,
                searchOf(request));
        return CompletableFuture.allOf(workshop, settings, page).thenApply(_ -> new WorkshopQuestionsScreen(
                workshop.join().topic().status(),
                workshop.join().actions(),
                QuestionCountItem.of(workshop.join()),
                page.join().map(question -> WorkshopQuestionRow.of(question, playerId.value(),
                        settings.join().language()))));
    }

    public CompletableFuture<QuestionEditorScreen> editor(UserIdentifier playerId, String topicId, String questionId) {
        CompletableFuture<WorkshopTopic> workshop = topics.workshopTopic(topicId, playerId);
        CompletableFuture<WorkshopQuestion> question = topics.editorQuestion(questionId, playerId);
        return workshop.thenCombine(question, (topic, found) -> QuestionEditorScreen.of(found, topic.frozen()));
    }

    public CompletableFuture<ModerationScreen> moderation(UserIdentifier playerId, String topicId,
                                                          ModerationScreenRequest request) {
        CompletableFuture<PlayerSettings> settings = players.settings(playerId);
        CompletableFuture<SearchResponse<WorkshopQuestion>> pending = topics.editorQuestions(topicId, playerId,
                SearchRules.of(
                        List.of(SearchRules.equalTo("status", QuestionStatus.PENDING.name())),
                        SearchRules.ascending("createdAt"),
                        ScreenPages.of(request.page(), request.size())));
        CompletableFuture<List<ReportedQuestion>> reported = topics.reportedQuestions(topicId, playerId);
        return CompletableFuture.allOf(settings, pending, reported).thenApply(_ -> {
            Language language = settings.join().language();
            return new ModerationScreen(
                    pending.join().map(question -> ModerationQuestionItem.of(question, playerId.value(), language)),
                    reported.join().stream().map(question -> ReportedQuestionItem.of(question, language)).toList());
        });
    }

    /** La recherche de Questions : statut (sans : tout sauf les archivées), traduction, saisie libre, tri, page. */
    private static SearchRequest searchOf(WorkshopQuestionsScreenRequest request) {
        List<FilterRequest> filters = new ArrayList<>();
        if (request.status() == null) {
            filters.add(SearchRules.notEqualTo("status", QuestionStatus.ARCHIVED.name()));
        } else {
            filters.add(SearchRules.equalTo("status", request.status().name()));
        }
        if (request.translated() != null) {
            filters.add(SearchRules.equalTo("translated", request.translated()));
        }
        return SearchRules.of(filters, sortOf(request.sort()), ScreenPages.of(request.page(), request.size()))
                .withQuery(request.q());
    }

    private static SortRequest sortOf(@Nullable WorkshopQuestionSort sort) {
        if (sort == null) {
            return SearchRules.descending("createdAt");
        }
        return switch (sort) {
            case RECENT -> SearchRules.descending("createdAt");
            case OLDEST -> SearchRules.ascending("createdAt");
            case MOST_REPORTED -> SearchRules.descending("openReports");
            case ALPHABETICAL -> SearchRules.ascending("textFr");
        };
    }
}
