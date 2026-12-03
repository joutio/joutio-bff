package com.joutio.bff.application;

import com.joutio.game.domain.exception.GameExceptions;
import com.joutio.game.domain.model.Game;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Lectures du duel hors catalogue : la partie elle-même est la requête vivante {@code game} ({@code GameCatalog}). */
@Service
public class GameService {

    private final QueryGateway queryGateway;

    public GameService(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    /**
     * La partie, ou {@code GameNotFoundProblem} : {@code GetGameQuery} répond {@code null} tant que la partie n'est pas
     * projetée.
     */
    public static Game found(@Nullable Game game, String gameId) {
        if (game == null) {
            throw new GameExceptions.GameNotFoundProblem(gameId);
        }
        return game;
    }

    /** Parties en cours du joueur, les plus récentes d'abord : lues une fois, chacune suivie ensuite par {@code game}. */
    public CompletableFuture<List<Game>> activeGames(String playerId) {
        return queryGateway.query(new GameQuery.GetActiveGamesQuery(playerId),
                QueryResponseTypes.multipleInstancesOf(Game.class));
    }
}
