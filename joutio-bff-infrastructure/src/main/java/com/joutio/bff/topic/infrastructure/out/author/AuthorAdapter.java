package com.joutio.bff.topic.infrastructure.out.author;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.bff.topic.domain.model.AuthorSnapshot;
import com.joutio.bff.topic.domain.model.CreationLimits;
import com.joutio.bff.topic.domain.model.TopicPlan;
import com.joutio.bff.topic.domain.model.TopicQuestions;
import com.joutio.bff.topic.domain.port.out.AuthorPort;
import com.joutio.bff.topic.domain.port.out.TopicReadPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.UserEntitlements;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.query.Question;
import com.joutio.theme.domain.query.Topic;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Compose l'auteur (le joueur connecté : son Premium et son rôle, plafonds du BFF) et le plan d'un sujet (theme, puis
 * Premium effectif de son créateur chez identity et sujets publiés, lus en parallèle).
 */
@Component
@SecondaryAdapter
public class AuthorAdapter implements AuthorPort {

    private final QueryGateway queryGateway;
    private final TopicReadPort topics;
    private final CreationLimits limits;

    public AuthorAdapter(QueryGateway queryGateway, TopicReadPort topics, CreationLimits limits) {
        this.queryGateway = queryGateway;
        this.topics = topics;
        this.limits = limits;
    }

    @Override
    public CompletableFuture<AuthorSnapshot> author(SessionPlayer player) {
        AuthorSnapshot author = new AuthorSnapshot(player.userId(), player.premium(), player.admin(), limits);
        return CompletableFuture.completedFuture(author);
    }

    @Override
    public CompletableFuture<Optional<TopicPlan>> topicPlan(TopicIdentifier topicId) {
        return topics.topic(topicId).thenCompose(this::planOf);
    }

    @Override
    public CompletableFuture<Optional<TopicPlan>> questionTopicPlan(QuestionIdentifier questionId) {
        return topics.question(questionId).thenCompose(this::planOfQuestion);
    }

    @Override
    public CompletableFuture<TopicQuestions> questions(TopicIdentifier topicId) {
        return topics.questionsOf(topicId).thenApply(questions -> new TopicQuestions(questions.stream()
                .map(Question::status)
                .toList()));
    }

    private CompletableFuture<Optional<TopicPlan>> planOfQuestion(@Nullable Question question) {
        if (question == null) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        return topicPlan(question.topicId());
    }

    private CompletableFuture<Optional<TopicPlan>> planOf(@Nullable Topic topic) {
        if (topic == null) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        CompletableFuture<Boolean> creatorPremium = premium(new UserIdentifier(topic.creatorId().value()));
        CompletableFuture<Long> published = topics.publishedTopicCount(topic.creatorId());
        return creatorPremium.thenCombine(published, (premium, count) -> Optional.of(new TopicPlan(
                topic.topicId(),
                topic.creatorId(),
                topic.status(),
                premium,
                count)));
    }

    /** Le Premium effectif d'un autre joueur (créateur d'un sujet, membre d'équipe), tel qu'identity le juge. */
    @Override
    public CompletableFuture<Boolean> premium(UserIdentifier userId) {
        return queryGateway.query(
                        new UserQuery.GetUserEntitlementsQuery(userId),
                        QueryResponseTypes.instanceOf(UserEntitlements.class))
                .thenApply(UserEntitlements::premium);
    }
}
