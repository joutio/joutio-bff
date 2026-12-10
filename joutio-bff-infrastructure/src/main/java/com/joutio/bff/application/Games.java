package com.joutio.bff.application;

import com.joutio.game.domain.exception.GameProblems;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.query.Game;
import org.jspecify.annotations.Nullable;

/** La partie lue par une préparation de commande. */
final class Games {

    private Games() {
    }

    /**
     * La partie, ou {@code GameNotFoundProblem} : {@code GetGameQuery} répond {@code null} tant que la partie n'est pas
     * projetée.
     */
    static Game found(@Nullable Game game, String gameId) {
        if (game == null) {
            throw new GameProblems.GameNotFoundProblem(new GameIdentifier(gameId));
        }
        return game;
    }
}
