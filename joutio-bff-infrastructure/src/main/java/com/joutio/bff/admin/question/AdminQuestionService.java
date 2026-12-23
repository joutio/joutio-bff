package com.joutio.bff.admin.question;

import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.model.TopicNames;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.QuestionReportStats;
import com.joutio.theme.domain.query.StaffQuestionDetail;
import com.joutio.theme.domain.query.StaffTopicOption;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Lit les questions de la console chez theme et les compose avec les noms des sujets et les cartes des signalants :
 * catalogue, file des signalées, dossier, sujets et compteurs.
 */
@Service
public class AdminQuestionService {

    private final TopicReads topics;
    private final PlayerReads players;

    public AdminQuestionService(TopicReads topics, PlayerReads players) {
        this.topics = topics;
        this.players = players;
    }

    /** Le catalogue complet des questions. */
    public CompletableFuture<SearchResponse<AdminQuestionRow>> questions(AdminQuestionsScreenRequest request) {
        List<FilterRequest> filters = new ArrayList<>();
        if (request.topicId() != null) {
            filters.add(SearchRules.equalTo("topicId", request.topicId()));
        }
        if (request.status() != null) {
            filters.add(SearchRules.equalTo("status", request.status().name()));
        }
        if (request.difficulty() != null) {
            filters.add(SearchRules.equalTo("difficulty", request.difficulty().name()));
        }
        if (Boolean.TRUE.equals(request.reportedOnly())) {
            filters.add(SearchRules.greaterThan("totalReports", 0));
        }
        String order = "updatedAt";
        if (request.sort() == QuestionSort.RECENT_CREATED) {
            order = "createdAt";
        }
        return rows(SearchRules.of(filters, SearchRules.descending(order),
                ScreenPages.of(request.page(), request.size())).withQuery(request.q()));
    }

    /** La file des questions signalées, groupée par question. */
    public CompletableFuture<SearchResponse<AdminQuestionRow>> reports(AdminQuestionReportsScreenRequest request) {
        String counted = "openReports";
        if (request.queue() == QuestionReportQueue.ALL) {
            counted = "totalReports";
        }
        List<FilterRequest> filters = new ArrayList<>();
        filters.add(SearchRules.greaterThan(counted, 0));
        if (request.topicId() != null) {
            filters.add(SearchRules.equalTo("topicId", request.topicId()));
        }
        if (Boolean.TRUE.equals(request.suspendedOnly())) {
            filters.add(SearchRules.equalTo("status", QuestionStatus.SUSPENDED.name()));
        }
        String order = "lastReportedAt";
        if (request.sort() == QuestionReportSort.MOST_REPORTS) {
            order = "openReports";
        }
        return rows(SearchRules.of(filters, SearchRules.descending(order),
                ScreenPages.of(request.page(), request.size())));
    }

    /** Le dossier d'une question, avec le nom de son sujet et la carte de chaque signalant. */
    public CompletableFuture<AdminQuestionDossier> dossier(String questionId) {
        CompletableFuture<StaffQuestionDetail> detail = topics.staffQuestion(questionId);
        CompletableFuture<Map<String, TopicNames>> names = topicNames();
        CompletableFuture<Map<String, PlayerCard>> reporters = detail.thenCompose(found -> players
                .profiles(found.reports().stream().map(report -> report.reporterId().value()).distinct().toList())
                .thenApply(PlayerCard::byId));
        return CompletableFuture.allOf(detail, names, reporters).thenApply(_ ->
                AdminQuestionDossier.of(detail.join(), names.join(), reporters.join()));
    }

    /** Tous les sujets, brouillons compris, pour les filtres et la création. */
    public CompletableFuture<List<StaffTopicOption>> topics() {
        return topics.staffTopics();
    }

    public CompletableFuture<QuestionReportStats> stats() {
        return topics.questionReportStats();
    }

    /** Une page de questions, chacune avec le nom de son sujet. */
    private CompletableFuture<SearchResponse<AdminQuestionRow>> rows(SearchRequest search) {
        CompletableFuture<SearchResponse<EditorQuestion>> page = topics.staffQuestions(search);
        return page.thenCombine(topicNames(), (found, names) ->
                found.map(question -> AdminQuestionRow.of(question, names)));
    }

    /** Les noms de tous les sujets, par identifiant. */
    private CompletableFuture<Map<String, TopicNames>> topicNames() {
        return topics.staffTopics().thenApply(options -> options.stream()
                .collect(Collectors.toUnmodifiableMap(option -> option.topicId().value(), StaffTopicOption::names)));
    }
}
