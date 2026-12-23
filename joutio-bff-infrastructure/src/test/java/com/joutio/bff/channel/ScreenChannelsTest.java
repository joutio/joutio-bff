package com.joutio.bff.channel;

import com.joutio.bff.screen.duel.DuelState;
import com.joutio.bff.screen.room.RoomState;
import com.joutio.bff.upstream.GameReads;
import com.joutio.bff.upstream.MatchmakingReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.query.Matchmaking;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.player.domain.query.PlayerSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.web.socket.messaging.SessionUnsubscribeEvent;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.security.Principal;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static com.joutio.bff.screen.GameFixtures.game;
import static com.joutio.bff.screen.ScreenFixtures.room;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Le canal de jeu : chaque changement du record est poussé au joueur comme l'état de son écran ; une recherche n'est
 * poussée qu'à son joueur, une partie qu'à ses deux joueurs ; le dernier désabonnement ferme le suivi.
 */
class ScreenChannelsTest {

    private static final Principal ME = () -> "me";

    private final MatchmakingReads matchmaking = mock(MatchmakingReads.class);
    private final GameReads games = mock(GameReads.class);
    private final PlayerReads players = mock(PlayerReads.class);
    private final SimpMessageSendingOperations messaging = mock(SimpMessageSendingOperations.class);
    private final ScreenChannels channels = new ScreenChannels(matchmaking, games, players, messaging);

    @AfterEach
    void tearDown() {
        channels.shutdown();
    }

    @Test
    void each_change_of_the_room_is_pushed_as_its_state_until_the_player_leaves() {
        Room room = room("r1", RoomOrigin.SHARED, RoomStatus.WAITING_PLAYERS, "t1", "me");
        AtomicInteger cancelled = new AtomicInteger();
        Sinks.Many<Room> changes = Sinks.many().multicast().directBestEffort();
        when(matchmaking.watchRoom(new RoomIdentifier("r1")))
                .thenReturn(changes.asFlux().doOnCancel(cancelled::incrementAndGet));

        channels.onSubscribe(subscribe("sub-1", "/user/queue/rooms/r1"));
        changes.tryEmitNext(room);

        verify(messaging).convertAndSendToUser("me", "/queue/rooms/r1", RoomState.of(room));
        channels.onUnsubscribe(unsubscribe("sub-1"));
        assertThat(cancelled).hasValue(1);
        assertThat(channels.openChannels()).isZero();
    }

    @Test
    void a_game_is_pushed_to_its_players_in_their_language_and_never_to_anyone_else() {
        when(players.settings(any(UserIdentifier.class))).thenReturn(completedFuture(PlayerSettings.defaults(
                new com.joutio.player.domain.identifier.PlayerIdentifier("me"))));
        when(games.watchGame(new GameIdentifier("g1"))).thenReturn(Flux.just(game("g1", GameStatus.IN_PROGRESS)));
        when(games.watchGame(new GameIdentifier("g2"))).thenReturn(Flux.just(
                game("g2", GameStatus.IN_PROGRESS, "ada", PlayerType.HUMAN, 0, 0,
                        List.of())));

        channels.onSubscribe(subscribe("sub-1", "/user/queue/games/g1"));
        channels.onSubscribe(new SessionSubscribeEvent(this, frame("sub-2", "/user/queue/games/g2"), () -> "zoe"));

        verify(messaging).convertAndSendToUser(eq("me"), eq("/queue/games/g1"), any(DuelState.class));
        verify(messaging, never()).convertAndSendToUser(eq("zoe"), any(), any(Object.class));
    }

    @Test
    void a_matchmaking_is_pushed_to_its_own_player_only() {
        Matchmaking theirs = mock(Matchmaking.class);
        when(theirs.playerId()).thenReturn(new PlayerIdentifier("ada"));
        when(matchmaking.watchMatchmaking(new MatchmakingIdentifier("k1"))).thenReturn(Flux.just(theirs));

        channels.onSubscribe(subscribe("sub-1", "/user/queue/matchmakings/k1"));

        verify(messaging, never()).convertAndSendToUser(any(), any(), any(Object.class));
    }

    private static SessionSubscribeEvent subscribe(String subscriptionId, String destination) {
        return new SessionSubscribeEvent(ScreenChannelsTest.class, frame(subscriptionId, destination), ME);
    }

    private static SessionUnsubscribeEvent unsubscribe(String subscriptionId) {
        StompHeaderAccessor frame = StompHeaderAccessor.create(StompCommand.UNSUBSCRIBE);
        frame.setSessionId("s1");
        frame.setSubscriptionId(subscriptionId);
        return new SessionUnsubscribeEvent(ScreenChannelsTest.class, message(frame), ME);
    }

    private static Message<byte[]> frame(String subscriptionId, String destination) {
        StompHeaderAccessor frame = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        frame.setSessionId("s1");
        frame.setSubscriptionId(subscriptionId);
        frame.setDestination(destination);
        return message(frame);
    }

    private static Message<byte[]> message(StompHeaderAccessor frame) {
        return MessageBuilder.createMessage(new byte[0], frame.getMessageHeaders());
    }
}
