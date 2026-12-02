package com.joutio.bff.application;

import com.joutio.bff.application.problem.BffError;
import com.joutio.bff.application.command.Caller;
import com.joutio.bff.infrastructure.in.api.request.CreateQuestionRequest;
import com.joutio.bff.infrastructure.in.api.request.CreateTopicRequest;
import com.joutio.bff.infrastructure.in.api.request.QuestionContentRequest;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.QuestionContent;
import com.joutio.theme.domain.model.QuestionEditorResponse;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.query.QuestionQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Atelier : préparation des créations du catalogue ({@code create-topic}, {@code create-question}, qui passent les
 * limites du plan et renvoient l'id créé) et lecture des questions d'un sujet, relayée depuis theme. Les droits sont
 * vérifiés par theme, depuis le {@link Requester} dont le Premium est préparé ici.
 */
@Service
public class TopicAuthoringService {

    private final QueryGateway queryGateway;
    private final PremiumAccessPolicy premium;
    private final TopicCreationLimitPolicy limits;

    public TopicAuthoringService(QueryGateway queryGateway, PremiumAccessPolicy premium,
                                 TopicCreationLimitPolicy limits) {
        this.queryGateway = queryGateway;
        this.premium = premium;
        this.limits = limits;
    }

    /**
     * Crée un brouillon. Un administrateur de Joutio ({@code ROLE_ADMIN}, jamais la requête) crée un sujet
     * « Officiel ».
     */
    public CompletableFuture<TopicCommand.CreateTopicCommand> create(Caller caller, CreateTopicRequest request) {
        boolean admin = caller.admin();
        CompletableFuture<Requester> requester = admin
                ? CompletableFuture.completedFuture(Requester.staff(caller.userId()))
                : requester(caller.userId());
        return requester.thenApply(who -> new TopicCommand.CreateTopicCommand(UUID.randomUUID().toString(), who,
                request.names(),
                request.description() == null ? Map.of() : Map.of(Language.FR, request.description()),
                request.category(), request.imageUrl(), null, null, admin));
    }

    /** Une question en attente ; un administrateur la crée en staff, hors limites du plan. */
    public CompletableFuture<QuestionCommand.CreateQuestionCommand> createQuestion(Caller caller,
                                                                                   CreateQuestionRequest request) {
        Map<Language, QuestionContent> contents = toContents(request.contents());
        CompletableFuture<Requester> requester = caller.admin()
                ? CompletableFuture.completedFuture(Requester.staff(caller.userId()))
                : limits.ensureCanAddQuestion(request.topicId()).thenCompose(_ -> requester(caller.userId()));
        return requester.thenApply(who -> new QuestionCommand.CreateQuestionCommand(UUID.randomUUID().toString(), who,
                request.topicId(), contents, request.correctAnswer(), request.imageUrl()));
    }

    /** Les questions de l'atelier, telles que theme les sert au lecteur (toutes, ou les siennes). */
    public CompletableFuture<List<QuestionEditorResponse>> questions(String topicId, String userId) {
        return requester(userId).thenCompose(who -> queryGateway.query(
                new QuestionQuery.GetTopicQuestionsQuery(topicId, who),
                QueryResponseTypes.multipleInstancesOf(QuestionEditorResponse.class)));
    }

    private CompletableFuture<Requester> requester(String userId) {
        return premium.premium(userId).thenApply(isPremium -> Requester.player(userId, isPremium));
    }

    private static Map<Language, QuestionContent> toContents(List<QuestionContentRequest> contents) {
        Map<Language, QuestionContent> result = new EnumMap<>(Language.class);
        for (QuestionContentRequest content : contents) {
            QuestionContent mapped = new QuestionContent(content.language(), content.text(),
                    toAnswers(content.answers()),
                    content.imageAlt() == null || content.imageAlt().isBlank() ? null : content.imageAlt().trim());
            if (result.putIfAbsent(content.language(), mapped) != null) {
                throw BffError.INVALID_QUESTION_REQUEST.problem("Duplicate content for language " + content.language());
            }
        }
        return result;
    }

    private static Map<QuestionChoice, String> toAnswers(List<QuestionContentRequest.AnswerRequest> answers) {
        Map<QuestionChoice, String> result = new EnumMap<>(QuestionChoice.class);
        for (QuestionContentRequest.AnswerRequest answer : answers) {
            if (result.put(answer.choice(), answer.text()) != null) {
                throw BffError.INVALID_QUESTION_REQUEST.problem("Duplicate answer choice " + answer.choice());
            }
        }
        return result;
    }
}
