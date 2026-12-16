package com.joutio.bff.topic.infrastructure.out.author;

import com.joutio.bff.premium.domain.port.in.ReadPremiumUseCase;
import com.joutio.bff.shared.domain.model.Caller;
import com.joutio.bff.topic.domain.model.AuthorSnapshot;
import com.joutio.bff.topic.domain.model.CreationLimits;
import com.joutio.bff.topic.domain.model.TopicPlan;
import com.joutio.bff.topic.domain.model.TopicQuestions;
import com.joutio.bff.topic.domain.port.out.AuthorPort;
import com.joutio.bff.topic.domain.port.out.TopicReadPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.query.Question;
import com.joutio.theme.domain.query.Topic;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Compose l'auteur (Premium par le contexte premium, rôle du jeton, plafonds du BFF) et le plan d'un sujet (theme, puis
 * Premium et sujets publiés de son créateur, lus en parallèle).
 */
@Component
@SecondaryAdapter
public class AuthorAdapter implements AuthorPort {

    private final ReadPremiumUseCase premiums;
    private final TopicReadPort topics;
    private final CreationLimits limits;

    public AuthorAdapter(ReadPremiumUseCase premiums, TopicReadPort topics, CreationLimits limits) {
        this.premiums = premiums;
        this.topics = topics;
        this.limits = limits;
    }

    @Override
    public CompletableFuture<AuthorSnapshot> author(Caller caller) {
        UserIdentifier authorId = new UserIdentifier(caller.userId());
        return premiums.premium(authorId)
                .thenApply(premium -> new AuthorSnapshot(authorId, premium, caller.admin(), limits));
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
        CompletableFuture<Boolean> creatorPremium = premiums.premium(new UserIdentifier(topic.creatorId().value()));
        CompletableFuture<Long> published = topics.publishedTopicCount(topic.creatorId());
        return creatorPremium.thenCombine(published, (premium, count) -> Optional.of(new TopicPlan(
                topic.topicId(),
                topic.creatorId(),
                topic.status(),
                premium,
                count)));
    }
}
