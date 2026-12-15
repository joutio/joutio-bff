package com.joutio.bff.application.policy;

import com.joutio.bff.application.config.CreationLimitsProperties;

import com.joutio.bff.application.query.Searches;

import com.joutio.bff.domain.exception.BffError;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.domain.model.search.FilterOperator;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.Question;
import com.joutio.theme.domain.query.QuestionQuery;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Plafonds de création appliqués côté serveur (premium/specs/entitlements.md § 4-5) :
 *
 * <ul>
 *   <li><b>Sujets publiés</b> par créateur : 1 gratuit, 10 Premium (vérifié à la publication ;
 *       les brouillons restent libres).</li>
 *   <li><b>Questions par sujet</b> : 30 gratuit, 150 Premium, selon le plan du <b>créateur</b> du
 *       sujet, quel que soit l'auteur. Comptent les questions en attente, approuvées ou
 *       suspendues ; ni les archivées ni les rejetées.</li>
 *   <li><b>Gel</b> : un créateur non Premium qui dépasse le plafond gratuit de sujets publiés (après
 *       expiration de Premium) ne peut plus modifier aucun de ses sujets publiés ni leurs questions,
 *       jusqu'à dépublier ou repasser Premium. Les brouillons, la dépublication, l'archivage et la
 *       suppression restent possibles ; rien n'est dépublié d'office.</li>
 * </ul>
 *
 * <p>Les sujets du compte système (seed) ne sont pas plafonnés. Un sujet ou une question inconnus passent : theme
 * refuse ensuite la commande.</p>
 */
@Service
public class TopicCreationLimitPolicy {

    /** Statuts qui occupent une place dans le plafond de questions. */
    static final Set<QuestionStatus> COUNTED =
            EnumSet.of(QuestionStatus.PENDING, QuestionStatus.APPROVED, QuestionStatus.SUSPENDED);

    /** Plafonds résolus pour un plan ({@link Integer#MAX_VALUE} = illimité). */
    public record CreationLimits(int publishedTopics, int questionsPerTopic) {
    }

    private final QueryGateway queryGateway;
    private final PremiumAccessPolicy premiumAccessPolicy;
    private final CreationLimitsProperties properties;

    public TopicCreationLimitPolicy(QueryGateway queryGateway,
                                    PremiumAccessPolicy premiumAccessPolicy,
                                    CreationLimitsProperties properties) {
        this.queryGateway = queryGateway;
        this.premiumAccessPolicy = premiumAccessPolicy;
        this.properties = properties;
    }

    public CreationLimits limits(boolean premium) {
        if (premium) {
            return new CreationLimits(
                    limit(properties.premiumPublishedTopics()),
                    limit(properties.premiumQuestionsPerTopic()));
        }
        return new CreationLimits(
                limit(properties.publishedTopics()),
                limit(properties.questionsPerTopic()));
    }

    /** Publication : place libre parmi les sujets publiés du créateur et taille du sujet. */
    public CompletableFuture<Void> ensureCanPublish(String topicId) {
        return topic(topicId).thenCompose(topic -> {
            if (exempt(topic)) {
                return done();
            }
            String creatorId = topic.creatorId().value();
            return premiumAccessPolicy.premium(creatorId).thenCompose(premium -> {
                CreationLimits limits = limits(premium);
                return publishedCount(creatorId, topicId)
                        .thenCombine(questionCount(topicId), (published, questions) -> {
                            if (published >= limits.publishedTopics()) {
                                throw BffError.TOPIC_QUOTA_EXCEEDED.problem().with("limit", limits.publishedTopics());
                            }
                            if (questions > limits.questionsPerTopic()) {
                                throw BffError.QUESTION_QUOTA_EXCEEDED.problem()
                                        .with("limit", limits.questionsPerTopic());
                            }
                            return null;
                        });
            });
        });
    }

    /**
     * Ajout d'une question (création, restauration, nouvelle soumission) : sujet non gelé et place
     * libre dans le plafond du créateur.
     */
    public CompletableFuture<Void> ensureCanAddQuestion(String topicId) {
        return topic(topicId).thenCompose(topic -> {
            if (exempt(topic)) {
                return done();
            }
            return premiumAccessPolicy.premium(topic.creatorId().value()).thenCompose(premium ->
                    ensureNotFrozen(topic, premium)
                            .thenCompose(_ -> questionCount(topicId))
                            .thenAccept(count -> {
                                int limit = limits(premium).questionsPerTopic();
                                if (count >= limit) {
                                    throw BffError.QUESTION_QUOTA_EXCEEDED.problem().with("limit", limit);
                                }
                            }));
        });
    }

    /** Édition d'une question existante : refusée si son sujet est gelé. */
    public CompletableFuture<Void> ensureQuestionEditable(String questionId) {
        return topicOfQuestion(questionId).thenCompose(topicId -> {
            if (topicId == null) {
                return done();
            }
            return ensureEditable(topicId);
        });
    }

    /** Une question revient en attente (resoumise, restaurée) : elle compte de nouveau dans la limite du sujet. */
    public CompletableFuture<Void> ensureQuestionCanReturn(String questionId) {
        return topicOfQuestion(questionId).thenCompose(topicId -> {
            if (topicId == null) {
                return done();
            }
            return ensureCanAddQuestion(topicId);
        });
    }

    /** Édition d'un sujet ou d'une question existante : refusée si le sujet est gelé. */
    public CompletableFuture<Void> ensureEditable(String topicId) {
        return topic(topicId).thenCompose(topic -> {
            if (exempt(topic) || topic.status() != TopicStatus.PUBLISHED) {
                return done();
            }
            return premiumAccessPolicy.premium(topic.creatorId().value())
                    .thenCompose(premium -> ensureNotFrozen(topic, premium));
        });
    }

    private CompletableFuture<@Nullable String> topicOfQuestion(String questionId) {
        return queryGateway.query(
                        new QuestionQuery.GetQuestionQuery(new QuestionIdentifier(questionId)),
                        QueryResponseTypes.instanceOf(Question.class))
                .thenApply(question -> {
                    if (question == null) {
                        return null;
                    }
                    return question.topicId().value();
                });
    }

    private CompletableFuture<Void> ensureNotFrozen(Topic topic, boolean premium) {
        if (premium || topic.status() != TopicStatus.PUBLISHED) {
            return done();
        }
        int freeLimit = limits(false).publishedTopics();
        return publishedCount(topic.creatorId().value(), null).thenAccept(published -> {
            if (published > freeLimit) {
                throw BffError.TOPIC_OVER_QUOTA.problem()
                        .with("topicId", topic.topicId().value())
                        .with("limit", freeLimit)
                        .with("published", published);
            }
        });
    }

    private CompletableFuture<@Nullable Topic> topic(String topicId) {
        return queryGateway.query(
                new TopicQuery.GetTopicQuery(new TopicIdentifier(topicId)),
                QueryResponseTypes.instanceOf(Topic.class));
    }

    /** Sujets publiés du créateur, hors {@code excludedTopicId} (le sujet en cours de publication). */
    private CompletableFuture<Long> publishedCount(String creatorId, @Nullable String excludedTopicId) {
        List<FilterRequest> filters = new ArrayList<>();
        filters.add(Searches.equalTo("creatorId", creatorId));
        filters.add(Searches.equalTo("status", TopicStatus.PUBLISHED.name()));
        if (excludedTopicId != null) {
            filters.add(new FilterRequest("topicId", FilterOperator.NOT_EQUALS, excludedTopicId, null, null));
        }
        SearchRequest request = Searches.of(filters, Searches.descending("updatedAt"), 0, 1);
        return queryGateway.query(new TopicQuery.SearchTopicsQuery(request),
                        QueryResponseTypes.searchResponseOf(Topic.class))
                .thenApply(page -> page.totalElements());
    }

    private CompletableFuture<Integer> questionCount(String topicId) {
        return queryGateway.query(
                        new QuestionQuery.GetQuestionsByTopicQuery(new TopicIdentifier(topicId)),
                        QueryResponseTypes.multipleInstancesOf(Question.class))
                .thenApply(TopicCreationLimitPolicy::countQuestions);
    }

    static int countQuestions(List<Question> questions) {
        return (int) questions.stream().filter(question -> COUNTED.contains(question.status())).count();
    }

    /** Un sujet inconnu, ou du compte système, n'est pas plafonné. */
    private static boolean exempt(@Nullable Topic topic) {
        if (topic == null) {
            return true;
        }
        return JoutioConstants.SYSTEM_USER_ID.equals(topic.creatorId().value());
    }

    private static CompletableFuture<Void> done() {
        return CompletableFuture.completedFuture(null);
    }

    private static int limit(int configured) {
        if (configured <= 0) {
            return Integer.MAX_VALUE;
        }
        return configured;
    }
}
