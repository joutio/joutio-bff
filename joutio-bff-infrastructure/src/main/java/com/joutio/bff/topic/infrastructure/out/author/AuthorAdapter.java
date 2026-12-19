package com.joutio.bff.topic.infrastructure.out.author;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.topic.application.aggregate.Author;
import com.joutio.bff.topic.application.port.out.AuthorPort;
import com.joutio.bff.topic.application.port.out.TopicReadPort;
import com.joutio.bff.topic.domain.command.AuthorCommand.CreateQuestionCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.CreateTopicCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.EditQuestionCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.EditTopicCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.PublishTopicCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.ReturnQuestionCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand;
import com.joutio.bff.topic.domain.model.CreationLimits;
import com.joutio.bff.topic.domain.model.TopicPlan;
import com.joutio.bff.topic.domain.model.TopicQuestions;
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
    public CompletableFuture<Author> author(AuthorCommand command) {
        SessionPlayer player = command.author();
        return switch (command) {
            case CreateTopicCommand _ -> author(player);
            case CreateQuestionCommand create -> withPlanAndQuestions(player, create.topicId());
            case PublishTopicCommand publish -> withPlanAndQuestions(player, publish.topicId());
            case EditTopicCommand edit -> topicPlan(edit.topicId())
                    .thenApply(plan -> restore(player, plan, TopicQuestions.none()));
            case EditQuestionCommand edit -> questionTopicPlan(edit.questionId())
                    .thenApply(plan -> restore(player, plan, TopicQuestions.none()));
            case ReturnQuestionCommand returning -> questionTopicPlan(returning.questionId())
                    .thenCompose(plan -> questionsOf(plan).thenApply(questions -> restore(player, plan, questions)));
        };
    }

    @Override
    public CompletableFuture<Author> author(SessionPlayer player) {
        return CompletableFuture.completedFuture(restore(player, Optional.empty(), TopicQuestions.none()));
    }

    private Author restore(SessionPlayer player, Optional<TopicPlan> plan, TopicQuestions questions) {
        return Author.restore(player.userId(), player.premium(), player.admin(), limits, plan, questions);
    }

    private CompletableFuture<Author> withPlanAndQuestions(SessionPlayer player, TopicIdentifier topicId) {
        CompletableFuture<Optional<TopicPlan>> plan = topicPlan(topicId);
        CompletableFuture<TopicQuestions> questions = questions(topicId);
        return plan.thenCombine(questions, (topicPlan, topicQuestions) -> restore(player, topicPlan, topicQuestions));
    }

    /** Le plan du sujet ; vide pour un sujet inconnu (theme refuse ensuite la commande). */
    private CompletableFuture<Optional<TopicPlan>> topicPlan(TopicIdentifier topicId) {
        return topics.topic(topicId).thenCompose(this::planOf);
    }

    /** Le plan du sujet de la question ; vide pour une question inconnue. */
    private CompletableFuture<Optional<TopicPlan>> questionTopicPlan(QuestionIdentifier questionId) {
        return topics.question(questionId).thenCompose(this::planOfQuestion);
    }

    private CompletableFuture<TopicQuestions> questions(TopicIdentifier topicId) {
        return topics.questionsOf(topicId).thenApply(questions -> new TopicQuestions(questions.stream()
                .map(Question::status)
                .toList()));
    }

    /** Les questions du sujet connu ; aucune pour une question inconnue. */
    private CompletableFuture<TopicQuestions> questionsOf(Optional<TopicPlan> plan) {
        if (plan.isEmpty()) {
            return CompletableFuture.completedFuture(TopicQuestions.none());
        }
        return questions(plan.get().topicId());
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

    /** Le Premium effectif du créateur d'un sujet, tel qu'identity le juge. */
    private CompletableFuture<Boolean> premium(UserIdentifier userId) {
        return queryGateway.query(
                        new UserQuery.GetUserEntitlementsQuery(userId),
                        QueryResponseTypes.instanceOf(UserEntitlements.class))
                .thenApply(UserEntitlements::premium);
    }
}
