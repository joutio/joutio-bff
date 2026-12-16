package com.joutio.bff.shared.domain.model;

import com.joutio.game.domain.exception.GameProblems;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.query.Game;
import org.jspecify.annotations.Nullable;

/** La partie lue par une préparation de commande. */
public final class GameRules {

    private GameRules() {
    }

    /**
     * La partie, ou {@code GameNotFoundProblem} : {@code GetGameQuery} répond {@code null} tant que la partie n'est pas
     * projetée.
     */
    public static Game found(@Nullable Game game, String gameId) {
        if (game == null) {
            throw new GameProblems.GameNotFoundProblem(new GameIdentifier(gameId));
        }
        return game;
    }
}
