package com.joutio.bff.application;

import com.joutio.bff.application.problem.BffError;
import com.joutio.game.domain.event.GameEvent;
import com.joutio.game.domain.exception.GameExceptions;
import com.joutio.game.domain.model.GameResultResponse;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Le duel côté joueur : réponses, abandon, annulation, historique d'événements et résultat. Le résultat est relayé tel
 * que game le sert (ids) ; le client compose le sujet, l'adversaire et la récompense ({@code game-reward}).
 */
@Service
public class GameService {

    private final QueryGateway queryGateway;

    public GameService(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    /** Résultat de la partie vu par le lecteur ; game refuse qui n'y a pas joué ({@code urn:joutio:game:accessDenied}). */
    public CompletableFuture<GameResultResponse> result(String gameId, String playerId) {
        return queryGateway.query(new GameQuery.GetGameResultQuery(gameId, playerId),
                QueryResponseTypes.instanceOf(GameResultResponse.class));
    }

    /**
     * Historique d'événements d'une partie — réservé à ses deux joueurs (REST et revue).
     *
     * <p>L'autorisation est dérivée du <b>flux d'événements</b> lui-même, et non de la projection
     * {@code game} écrite de façon asynchrone : la salle redirige l'arène dès {@code GAME_CREATED},
     * et une lecture de projection encore en retard produisait un 404 transitoire. Le premier événement,
     * {@code GameCreatedEvent}, porte les deux participants et suffit à autoriser la lecture.</p>
     */
    public CompletableFuture<List<EventEnvelope>> events(String gameId, String playerId) {
        return queryGateway.query(
                        new GameQuery.GetGameEventsQuery(gameId),
                        QueryResponseTypes.multipleInstancesOf(EventEnvelope.class))
                .thenCompose(envelopes -> {
                    Optional<GameEvent.GameCreatedEvent> created = envelopes.stream()
                            .map(EventEnvelope::payload)
                            .filter(GameEvent.GameCreatedEvent.class::isInstance)
                            .map(GameEvent.GameCreatedEvent.class::cast)
                            .findFirst();
                    if (created.isEmpty()) {
                        return CompletableFuture.failedFuture(new GameExceptions.GameNotFoundProblem(gameId));
                    }
                    GameEvent.GameCreatedEvent game = created.get();
                    boolean participant = playerId.equals(game.player1Id()) || playerId.equals(game.player2Id());
                    return participant
                            ? CompletableFuture.completedFuture(envelopes)
                            : CompletableFuture.failedFuture(
                                    BffError.GAME_ACCESS_DENIED.problem().with("gameId", gameId));
                });
    }
}
