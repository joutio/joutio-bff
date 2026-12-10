package com.joutio.bff.application;

import com.joutio.bff.application.command.Caller;
import com.joutio.bff.application.problem.BffError;
import com.joutio.bff.infrastructure.in.api.request.CreateQuestionRequest;
import com.joutio.bff.infrastructure.in.api.request.CreateTopicRequest;
import com.joutio.bff.infrastructure.in.api.request.QuestionContentRequest;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.ImageAlt;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.QuestionAnswers;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.QuestionContent;
import com.joutio.theme.domain.model.QuestionContents;
import com.joutio.theme.domain.model.QuestionText;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.model.TopicDescription;
import com.joutio.theme.domain.model.TopicDescriptions;
import com.joutio.theme.domain.model.TopicName;
import com.joutio.theme.domain.model.TopicNames;
import com.joutio.theme.domain.model.TopicTitles;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.QuestionQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Atelier : préparation des créations du catalogue ({@code create-topic}, {@code create-question}, qui passent les
 * limites du plan et renvoient l'id créé) et lecture des questions d'un sujet, relayée depuis theme. Les droits sont
 * vérifiés par theme, depuis le {@link Requester} préparé par {@link Requesters}.
 */
@Service
public class TopicAuthoringService {

    private final QueryGateway queryGateway;
    private final Requesters requesters;
    private final TopicCreationLimitPolicy limits;

    public TopicAuthoringService(QueryGateway queryGateway, Requesters requesters, TopicCreationLimitPolicy limits) {
        this.queryGateway = queryGateway;
        this.requesters = requesters;
        this.limits = limits;
    }

    /**
     * Crée un brouillon. Un administrateur de Joutio ({@code ROLE_ADMIN}, jamais la requête) crée un sujet
     * « Officiel ».
     */
    public CompletableFuture<TopicCommand.CreateTopicCommand> create(Caller caller, CreateTopicRequest request) {
        TopicNames names = names(request.names());
        TopicDescriptions descriptions = TopicDescriptions.NONE;
        if (request.description() != null && !request.description().isBlank()) {
            descriptions = new TopicDescriptions(Map.of(Language.FR, new TopicDescription(request.description())));
        }
        TopicDescriptions topicDescriptions = descriptions;
        MediaUrl imageUrl = mediaUrl(request.imageUrl());
        return requesters.of(caller).thenApply(requester -> new TopicCommand.CreateTopicCommand(
                new TopicIdentifier(UUID.randomUUID().toString()),
                requester,
                names,
                topicDescriptions,
                request.category(),
                imageUrl,
                null,
                TopicTitles.NONE,
                caller.admin(),
                Instant.now()));
    }

    /** Une question en attente ; un administrateur la crée en staff, hors limites du plan. */
    public CompletableFuture<QuestionCommand.CreateQuestionCommand> createQuestion(Caller caller,
                                                                                   CreateQuestionRequest request) {
        QuestionContents contents = contents(request.contents());
        MediaUrl imageUrl = mediaUrl(request.imageUrl());
        CompletableFuture<Void> limit = CompletableFuture.completedFuture(null);
        if (!caller.admin()) {
            limit = limits.ensureCanAddQuestion(request.topicId());
        }
        return limit.thenCompose(_ -> requesters.of(caller))
                .thenApply(requester -> new QuestionCommand.CreateQuestionCommand(
                        new QuestionIdentifier(UUID.randomUUID().toString()),
                        requester,
                        new TopicIdentifier(request.topicId()),
                        contents,
                        request.correctAnswer(),
                        imageUrl,
                        Instant.now()));
    }

    /** Les questions de l'atelier, telles que theme les sert au lecteur (toutes, ou les siennes). */
    public CompletableFuture<List<EditorQuestion>> questions(String topicId, String userId) {
        return requesters.player(userId).thenCompose(requester -> queryGateway.query(
                new QuestionQuery.GetEditorQuestionsQuery(new TopicIdentifier(topicId), requester),
                QueryResponseTypes.multipleInstancesOf(EditorQuestion.class)));
    }

    /** Une URL absente ou vide : pas d'image. */
    public static @Nullable MediaUrl mediaUrl(@Nullable String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        return new MediaUrl(url.trim());
    }

    /** Le contenu d'une langue : texte, quatre réponses, description facultative de l'image. */
    public static QuestionContent content(QuestionContentRequest content) {
        ImageAlt imageAlt = null;
        if (content.imageAlt() != null && !content.imageAlt().isBlank()) {
            imageAlt = new ImageAlt(content.imageAlt());
        }
        return new QuestionContent(
                content.language(),
                new QuestionText(content.text()),
                answers(content.answers()),
                imageAlt);
    }

    private static TopicNames names(Map<Language, String> names) {
        Map<Language, TopicName> values = new EnumMap<>(Language.class);
        names.forEach((language, name) -> values.put(language, new TopicName(name)));
        return new TopicNames(values);
    }

    private static QuestionContents contents(List<QuestionContentRequest> contents) {
        Map<Language, QuestionContent> values = new EnumMap<>(Language.class);
        for (QuestionContentRequest content : contents) {
            QuestionContent mapped = content(content);
            if (values.putIfAbsent(content.language(), mapped) != null) {
                throw BffError.INVALID_QUESTION_REQUEST.problem("Duplicate content for language " + content.language());
            }
        }
        return new QuestionContents(values);
    }

    private static QuestionAnswers answers(List<QuestionContentRequest.AnswerRequest> answers) {
        Map<QuestionChoice, String> values = new EnumMap<>(QuestionChoice.class);
        for (QuestionContentRequest.AnswerRequest answer : answers) {
            if (values.put(answer.choice(), answer.text()) != null) {
                throw BffError.INVALID_QUESTION_REQUEST.problem("Duplicate answer choice " + answer.choice());
            }
        }
        return new QuestionAnswers(values);
    }
}
