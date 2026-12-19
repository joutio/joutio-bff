package com.joutio.bff.topic;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.topic.application.aggregate.Author;
import com.joutio.bff.topic.application.port.out.AuthorPort;
import com.joutio.bff.topic.domain.command.AuthorCommand;
import com.joutio.bff.topic.domain.model.CreationLimits;
import com.joutio.bff.topic.domain.model.TopicPlan;
import com.joutio.bff.topic.domain.model.TopicQuestions;
import com.joutio.theme.domain.model.QuestionStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Faux {@link AuthorPort} : l'auteur tel que sa session le décrit, chargé pour toute commande avec le plan et les
 * questions réglés par le test (un sujet inconnu sans question par défaut).
 */
public final class FakeAuthorPort implements AuthorPort {

    public static final CreationLimits LIMITS = new CreationLimits(1, 10, 30, 150);

    public Optional<TopicPlan> plan = Optional.empty();
    public final List<QuestionStatus> questions = new ArrayList<>();

    @Override
    public CompletableFuture<Author> author(AuthorCommand command) {
        return CompletableFuture.completedFuture(restore(command.author(), plan, new TopicQuestions(questions)));
    }

    @Override
    public CompletableFuture<Author> author(SessionPlayer player) {
        return CompletableFuture.completedFuture(restore(player, Optional.empty(), TopicQuestions.none()));
    }

    private static Author restore(SessionPlayer player, Optional<TopicPlan> plan, TopicQuestions questions) {
        return Author.restore(player.userId(), player.premium(), player.admin(), LIMITS, plan, questions);
    }
}
