package com.joutio.bff.report.domain.model;

import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/** La partie d'où part un signalement, lue chez game : son statut, ses joueurs, son sujet et ses manches. */
public record PlayedGame(GameIdentifier gameId,
                         GameStatus status,
                         Set<UserIdentifier> participants,
                         TopicIdentifier topicId,
                         List<PlayedRound> rounds) implements ValueObject {

    public PlayedGame {
        participants = Set.copyOf(participants);
        rounds = List.copyOf(rounds);
    }

    public boolean finished() {
        return status == GameStatus.FINISHED;
    }

    public boolean played(UserIdentifier userId) {
        return participants.contains(userId);
    }

    public boolean on(TopicIdentifier candidate) {
        return topicId.equals(candidate);
    }

    /** La manche où la question a été jouée, s'il y en a une. */
    public Optional<PlayedRound> round(QuestionIdentifier questionId) {
        return rounds.stream()
                .filter(round -> round.asked(questionId))
                .findFirst();
    }
}
