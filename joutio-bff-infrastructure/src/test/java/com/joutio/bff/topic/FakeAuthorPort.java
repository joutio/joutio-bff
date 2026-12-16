package com.joutio.bff.topic;

import com.joutio.bff.shared.domain.model.Caller;
import com.joutio.bff.topic.domain.model.AuthorSnapshot;
import com.joutio.bff.topic.domain.model.CreationLimits;
import com.joutio.bff.topic.domain.model.TopicPlan;
import com.joutio.bff.topic.domain.model.TopicQuestions;
import com.joutio.bff.topic.domain.port.out.AuthorPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.QuestionStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Faux {@link AuthorPort} : un auteur gratuit, un sujet inconnu et aucune question, sauf réglage. */
public final class FakeAuthorPort implements AuthorPort {

    public static final CreationLimits LIMITS = new CreationLimits(1, 10, 30, 150);

    public boolean premium;
    public Optional<TopicPlan> plan = Optional.empty();
    public final List<QuestionStatus> questions = new ArrayList<>();
    public int questionReads;

    @Override
    public CompletableFuture<AuthorSnapshot> author(Caller caller) {
        AuthorSnapshot snapshot = new AuthorSnapshot(
                new UserIdentifier(caller.userId()),
                premium,
                caller.admin(),
                LIMITS);
        return CompletableFuture.completedFuture(snapshot);
    }

    @Override
    public CompletableFuture<Optional<TopicPlan>> topicPlan(TopicIdentifier topicId) {
        return CompletableFuture.completedFuture(plan);
    }

    @Override
    public CompletableFuture<Optional<TopicPlan>> questionTopicPlan(QuestionIdentifier questionId) {
        return CompletableFuture.completedFuture(plan);
    }

    @Override
    public CompletableFuture<TopicQuestions> questions(TopicIdentifier topicId) {
        questionReads++;
        return CompletableFuture.completedFuture(new TopicQuestions(questions));
    }
}
