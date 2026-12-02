package com.joutio.bff.application;

import com.joutio.bff.application.problem.BffError;
import com.joutio.game.domain.event.GameEvent;
import com.joutio.game.domain.exception.GameExceptions;
import com.joutio.game.domain.model.Game;
import com.joutio.game.domain.model.GamePlayerType;
import com.joutio.game.domain.model.GameResultResponse;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;

import static com.joutio.bff.application.problem.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Le duel côté joueur : réponses tardives comptées, historique réservé aux joueurs, résultat relayé. */
class GameServiceTest {

    private final CommandGateway commandGateway = mock(CommandGateway.class);
    private final QueryGateway queryGateway = mock(QueryGateway.class);
    private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
    private final GameService service = new GameService(queryGateway);

    @Test
    void result_is_relayed_from_game_for_the_reader() {
        GameResultResponse result = new GameResultResponse("game-1", "topic-1", "player-1", "player-2",
                GameStatus.FINISHED, 120, 90, "player-1", false, null, 100, 20, 6, 3, 7, 7, 800, 900, List.of());
        when(queryGateway.query(any(GameQuery.GetGameResultQuery.class),
                ArgumentMatchers.<ResponseType<GameResultResponse>>any()))
                .thenReturn(CompletableFuture.completedFuture(result));

        assertThat(service.result("game-1", "player-1").join()).isSameAs(result);
        verify(queryGateway).query(org.mockito.ArgumentMatchers.eq(new GameQuery.GetGameResultQuery("game-1", "player-1")),
                ArgumentMatchers.<ResponseType<GameResultResponse>>any());
    }

    @Test
    void events_are_served_from_the_event_store_without_waiting_for_the_projection() {
        EventEnvelope created = gameCreatedEnvelope();
        stubEvents(List.of(created));

        List<EventEnvelope> events = service.events("game-1", "player-1").join();

        assertThat(events).containsExactly(created);
        // La projection game (asynchrone) ne doit plus conditionner le bootstrap de l'arène.
        verify(queryGateway, never()).query(
                any(GameQuery.GetGameByIdQuery.class),
                ArgumentMatchers.<ResponseType<Game>>any());
    }

    @Test
    void events_are_reserved_to_participants() {
        stubEvents(List.of(gameCreatedEnvelope()));

        assertThatThrownBy(() -> service.events("game-1", "intruder").join())
                .isInstanceOf(CompletionException.class)
                .cause().is(problem(BffError.GAME_ACCESS_DENIED));
    }

    @Test
    void events_return_not_found_when_the_game_has_no_events() {
        stubEvents(List.of());

        assertThatThrownBy(() -> service.events("game-1", "player-1").join())
                .isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(GameExceptions.GameNotFoundProblem.class);
    }

    private void stubEvents(List<EventEnvelope> envelopes) {
        when(queryGateway.query(
                any(GameQuery.GetGameEventsQuery.class),
                ArgumentMatchers.<ResponseType<List<EventEnvelope>>>any()))
                .thenReturn(CompletableFuture.completedFuture(envelopes));
    }

    private static EventEnvelope gameCreatedEnvelope() {
        Instant at = Instant.parse("2026-06-01T10:00:00Z");
        return EventEnvelope.of(
                "game-1",
                0,
                at,
                new GameEvent.GameCreatedEvent(
                        "game-1", "topic-1",
                        "player-1", "Alice",
                        "player-2", "Bob",
                        GamePlayerType.HUMAN,
                        List.of(),
                        null, null, null,
                        at));
    }

}
