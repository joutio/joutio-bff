package com.joutio.bff.report.domain.model;

import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Set;

/** La partie d'où part un signalement, lue chez game : son statut et ses joueurs. */
public record PlayedGame(GameIdentifier gameId,
                         GameStatus status,
                         Set<UserIdentifier> participants) implements ValueObject {

    public PlayedGame {
        participants = Set.copyOf(participants);
    }

    public boolean finished() {
        return status == GameStatus.FINISHED;
    }

    public boolean played(UserIdentifier userId) {
        return participants.contains(userId);
    }
}
