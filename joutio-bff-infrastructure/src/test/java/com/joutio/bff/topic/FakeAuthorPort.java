package com.joutio.bff.topic;

import com.joutio.bff.session.domain.model.SessionPlayer;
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
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Faux {@link AuthorPort} : l'auteur tel que sa session le décrit, un sujet inconnu, aucune question ni autre joueur Premium, sauf réglage. */
public final class FakeAuthorPort implements AuthorPort {

    public static final CreationLimits LIMITS = new CreationLimits(1, 10, 30, 150);

    public final Set<UserIdentifier> premiumPlayers = new HashSet<>();
    public Optional<TopicPlan> plan = Optional.empty();
    public final List<QuestionStatus> questions = new ArrayList<>();
    public int questionReads;

    @Override
    public CompletableFuture<AuthorSnapshot> author(SessionPlayer player) {
        AuthorSnapshot snapshot = new AuthorSnapshot(
                player.userId(),
                player.premium(),
                player.admin(),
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

    @Override
    public CompletableFuture<Boolean> premium(UserIdentifier userId) {
        return CompletableFuture.completedFuture(premiumPlayers.contains(userId));
    }
}
