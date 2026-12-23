package com.joutio.bff.channel;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.joutio.bff.session.application.port.in.CheckChannelSubscriptionUseCase;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.ChannelSubscribedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.ChannelUnsubscribedEvent;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent.SessionClosedEvent;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.CheckChannelSubscriptionQuery;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.bff.upstream.MatchmakingReads;
import com.joutio.matchmaking.domain.command.MatchmakingCommand.CancelMatchmakingCommand;
import com.joutio.matchmaking.domain.command.RoomCommand.EnterRoomCommand;
import com.joutio.matchmaking.domain.command.RoomCommand.LeaveRoomCommand;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.query.Matchmaking;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomParticipant;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * La présence en salle et en recherche, tirée des événements de session : l'entrée porte la seule intention du joueur,
 * attend la projection de la salle, n'a plus lieu si le joueur a quitté l'écran ; tout refus lui est poussé.
 */
class RoomPresenceTest {

    private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");
    private static final RoomIdentifier ROOM = new RoomIdentifier("r1");
    private static final MatchmakingIdentifier MATCHMAKING = new MatchmakingIdentifier("k1");
    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final com.joutio.player.domain.identifier.PlayerIdentifier SESSION_PLAYER =
            new com.joutio.player.domain.identifier.PlayerIdentifier("u1");
    private static final SessionIdentifier SESSION = new SessionIdentifier("s1");
    private static final SubscriptionIdentifier SUB = new SubscriptionIdentifier("sub-1");
    private static final SessionChannel ROOM_CHANNEL = new ScreenChannel.Room(ROOM).sessionChannel();
    private static final SessionChannel MATCHMAKING_CHANNEL = new SessionChannel(new ScreenChannel.Matchmaking(MATCHMAKING).destination());

    private final MatchmakingReads reads = mock(MatchmakingReads.class);
    private final CommandGateway commands = mock(CommandGateway.class);
    private final CheckChannelSubscriptionUseCase subscriptions = mock(CheckChannelSubscriptionUseCase.class);
    private final SimpMessagingTemplate messaging = mock(SimpMessagingTemplate.class);

    private final RoomPresence presence =
            new RoomPresence(reads, commands, subscriptions, messaging);

    RoomPresenceTest() {
        when(subscriptions.isSubscribed(any())).thenReturn(true);
        when(commands.send(any())).thenReturn(CompletableFuture.completedFuture(null));
        when(reads.room(ROOM)).thenReturn(CompletableFuture.completedFuture(room()));
        when(reads.projectedRoom(ROOM)).thenReturn(CompletableFuture.completedFuture(room()));
        when(reads.matchmaking(MATCHMAKING)).thenReturn(CompletableFuture.completedFuture(mock(Matchmaking.class)));
    }

    @Test
    void the_first_subscription_to_a_room_channel_enters_with_the_intent_of_the_player_only() {
        presence.on(new ChannelSubscribedEvent(SESSION_PLAYER, SESSION, SUB, ROOM_CHANNEL, NOW, false));

        verify(commands).send(new EnterRoomCommand(ROOM, PLAYER));
        verifyNoInteractions(messaging);
    }

    @Test
    void a_channel_already_held_or_a_search_channel_enters_nothing() {
        presence.on(new ChannelSubscribedEvent(SESSION_PLAYER, SESSION, SUB, ROOM_CHANNEL, NOW, true));
        presence.on(new ChannelSubscribedEvent(SESSION_PLAYER, SESSION, SUB, MATCHMAKING_CHANNEL, NOW, false));

        verifyNoInteractions(commands);
    }

    @Test
    void the_last_subscription_removed_leaves_the_room_or_cancels_the_search() {
        presence.on(new ChannelUnsubscribedEvent(SESSION_PLAYER, SESSION, SUB, ROOM_CHANNEL, NOW, false));
        presence.on(new ChannelUnsubscribedEvent(SESSION_PLAYER, SESSION, SUB, MATCHMAKING_CHANNEL, NOW, false));

        verify(commands).send(new LeaveRoomCommand(ROOM, PLAYER, RoomLeaveReason.LEFT));
        verify(commands).send(new CancelMatchmakingCommand(MATCHMAKING, PLAYER, MatchmakingCancelReason.PLAYER_LEFT));
    }

    @Test
    void a_subscription_removed_while_the_channel_is_still_held_leaves_nothing() {
        presence.on(new ChannelUnsubscribedEvent(SESSION_PLAYER, SESSION, SUB, ROOM_CHANNEL, NOW, true));

        verifyNoInteractions(commands);
    }

    @Test
    void a_closed_session_leaves_offline_the_channels_it_released() {
        presence.on(new SessionClosedEvent(SESSION_PLAYER, SESSION, NOW, 0, Set.of(ROOM_CHANNEL, MATCHMAKING_CHANNEL)));

        verify(commands).send(new LeaveRoomCommand(ROOM, PLAYER, RoomLeaveReason.OFFLINE));
        verify(commands).send(new CancelMatchmakingCommand(MATCHMAKING, PLAYER, MatchmakingCancelReason.PLAYER_LEFT));
    }

    @Test
    void a_room_or_a_ticket_already_purged_is_not_left() {
        when(reads.room(ROOM)).thenReturn(CompletableFuture.completedFuture(null));
        when(reads.matchmaking(MATCHMAKING)).thenReturn(CompletableFuture.completedFuture(null));

        presence.on(new SessionClosedEvent(SESSION_PLAYER, SESSION, NOW, 0, Set.of(ROOM_CHANNEL, MATCHMAKING_CHANNEL)));

        verifyNoInteractions(commands);
    }

    @Test
    void a_refusal_of_matchmaking_is_pushed_with_its_problem() throws Exception {
        Map<String, Object> details = Map.of(
                "type", "urn:joutio:room:alreadyFull",
                "title", "Room full",
                "detail", "Cette salle a déjà un second participant");
        when(commands.send(any())).thenReturn(
                CompletableFuture.failedFuture(new CommandExecutionException("full", null, details)));

        presence.enter(ROOM, PLAYER).join();

        assertThat(new ObjectMapper().writeValueAsString(pushed())).isEqualTo("""
                {"roomId":"r1","problem":{"type":"urn:joutio:room:alreadyFull","title":"Room full",\
                "detail":"Cette salle a déjà un second participant"}}""");
    }

    @Test
    void a_room_still_unknown_after_its_projection_grace_is_refused() {
        when(reads.projectedRoom(ROOM)).thenReturn(CompletableFuture.completedFuture(null));

        presence.enter(ROOM, PLAYER).join();

        assertThat(((RoomPresence.Refusal) pushed()).problem().type()).isEqualTo("urn:joutio:room:notFound");
        verify(commands, never()).send(any());
    }

    @Test
    void a_player_who_left_the_room_screen_while_it_was_projected_does_not_enter() {
        when(subscriptions.isSubscribed(new CheckChannelSubscriptionQuery(SESSION_PLAYER, ROOM_CHANNEL)))
                .thenReturn(false);

        presence.enter(ROOM, PLAYER).join();

        verify(commands, never()).send(any());
        verifyNoInteractions(messaging);
    }

    private Object pushed() {
        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(messaging).convertAndSendToUser(eq("u1"), eq(RoomPresence.REFUSALS), payload.capture());
        return payload.getValue();
    }

    private static Room room() {
        return new Room(
                ROOM,
                new TopicIdentifier("t1"),
                RoomOrigin.SHARED,
                null,
                null,
                RoomStatus.WAITING_PLAYERS,
                List.of(new RoomParticipant(PLAYER, RoomParticipantRole.INITIATOR, false, null)),
                null,
                NOW,
                NOW.plusSeconds(60),
                null,
                NOW,
                1);
    }
}
