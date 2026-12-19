package com.joutio.bff.room.application.service;

import com.joutio.bff.room.application.port.out.RoomRefusalPort;
import com.joutio.bff.room.domain.command.EnterRoomCommand;
import com.joutio.bff.room.domain.model.RoomChannel;
import com.joutio.bff.room.domain.model.RoomRefusal;
import com.joutio.bff.session.application.port.in.CheckChannelSubscriptionUseCase;
import com.joutio.bff.session.domain.model.CheckChannelSubscriptionQuery;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.model.TopicXp;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomQuery;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.model.PlayerInterests;
import com.joutio.player.domain.model.Pseudonym;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.player.domain.query.RelationQuery;
import com.joutio.progression.domain.model.EloRating;
import com.joutio.progression.domain.model.Xp;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.progression.domain.query.TopicProgress;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * La préparation des duels (défi, revanche, salon partagé, salle bot) par le duelliste, et l'entrée dans une salle :
 * elle prépare l'instantané du joueur dans la commande ; une salle encore inconnue est réessayée tant que le joueur
 * reste sur son écran, tout autre refus est poussé au joueur.
 */
class RoomPresenceServiceTest {

    private static final RoomIdentifier ROOM = new RoomIdentifier("room-1");
    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("user-1");
    private static final RoomChannel ROOM_SCREEN = new RoomChannel(ROOM);
    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private final QueryGateway queryGateway = mock(QueryGateway.class);
    private final CommandGateway commandGateway = mock(CommandGateway.class);
    private final CheckChannelSubscriptionUseCase subscriptions = mock(CheckChannelSubscriptionUseCase.class);
    private final RoomRefusalPort refusals = mock(RoomRefusalPort.class);

    private final RoomPresenceService service = TestRooms.presence(
            queryGateway,
            commandGateway,
            subscriptions,
            refusals,
            Duration.ofMillis(600));

    RoomPresenceServiceTest() {
        when(subscriptions.isSubscribed(any())).thenReturn(true);
        topic(TopicStatus.PUBLISHED);
        answer(RelationQuery.GetBlockRelationsQuery.class, CompletableFuture.completedFuture(List.of()));
        when(commandGateway.send(any(RoomCommand.EnterRoomCommand.class)))
                .thenReturn(CompletableFuture.completedFuture(null));
        answer(ProgressionQuery.GetDuelProgressQuery.class,
                CompletableFuture.failedFuture(new IllegalStateException("no progression")));
        answer(ProgressionQuery.GetTopicProgressQuery.class,
                CompletableFuture.failedFuture(new IllegalStateException("no topic progression")));
    }

    @Test
    void enter_prepares_the_player_snapshot_in_the_command() {
        stubRoom();
        player();
        DuelProgress progress = mock(DuelProgress.class);
        when(progress.rating()).thenReturn(new EloRating(842));
        answer(ProgressionQuery.GetDuelProgressQuery.class, CompletableFuture.completedFuture(progress));
        TopicProgress topicProgress = mock(TopicProgress.class);
        when(topicProgress.xp()).thenReturn(new Xp(1_200));
        answer(ProgressionQuery.GetTopicProgressQuery.class, CompletableFuture.completedFuture(topicProgress));

        service.enter(new EnterRoomCommand(ROOM, PLAYER, NOW)).join();

        RoomCommand.EnterRoomCommand command = sentEnter();
        assertThat(command.roomId()).isEqualTo(ROOM);
        assertThat(command.playerId()).isEqualTo(PLAYER);
        assertThat(command.player().name().value()).isEqualTo("Alice");
        assertThat(command.player().language()).isEqualTo(Language.FR);
        assertThat(command.player().rating()).isEqualTo(new Rating(842));
        assertThat(command.player().topicXp()).isEqualTo(new TopicXp(1_200));
    }

    @Test
    void enter_falls_back_to_neutral_progression_when_missing() {
        stubRoom();
        player();

        service.enter(new EnterRoomCommand(ROOM, PLAYER, NOW)).join();

        RoomCommand.EnterRoomCommand command = sentEnter();
        assertThat(command.player().rating()).isNull();
        assertThat(command.player().topicXp()).isEqualTo(new TopicXp(0));
    }

    @Test
    void entering_a_room_of_an_unpublished_topic_is_refused_to_the_player() {
        stubRoom();
        player();
        topic(TopicStatus.DRAFT);

        service.enter(new EnterRoomCommand(ROOM, PLAYER, NOW)).join();

        RoomRefusal refusal = pushedRefusal();
        assertThat(refusal.type()).startsWith("urn:joutio:").isNotEqualTo("urn:joutio:room:presenceFailed");
        assertThat(refusal.roomNotFound()).isFalse();
    }

    @Test
    void a_refusal_of_matchmaking_is_pushed_with_its_problem() {
        stubRoom();
        player();
        Map<String, Object> details = Map.of(
                "type", "urn:joutio:room:full",
                "title", "Room full",
                "detail", "Cette salle a déjà un second participant");
        when(commandGateway.send(any(RoomCommand.EnterRoomCommand.class)))
                .thenReturn(CompletableFuture.failedFuture(new CommandExecutionException("full", null, details)));

        service.enter(new EnterRoomCommand(ROOM, PLAYER, NOW)).join();

        assertThat(pushedRefusal()).isEqualTo(new RoomRefusal(
                "urn:joutio:room:full",
                "Room full",
                "Cette salle a déjà un second participant"));
    }

    @Test
    void a_room_not_yet_projected_is_retried_until_it_exists() {
        player();
        when(queryGateway.query(isA(RoomQuery.GetRoomQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(null))
                .thenReturn(CompletableFuture.completedFuture(null))
                .thenReturn(CompletableFuture.completedFuture(room()));

        service.enter(new EnterRoomCommand(ROOM, PLAYER, NOW)).join();

        verify(commandGateway).send(any(RoomCommand.EnterRoomCommand.class));
        verify(subscriptions, timeout(1000).times(2)).isSubscribed(new CheckChannelSubscriptionQuery(
                new com.joutio.player.domain.identifier.PlayerIdentifier("user-1"),
                ROOM_SCREEN.channel()));
        verify(refusals, never()).refuse(any(), any(), any());
    }

    @Test
    void a_room_still_unknown_after_the_grace_is_refused() {
        answer(RoomQuery.GetRoomQuery.class, CompletableFuture.completedFuture(null));

        service.enter(new EnterRoomCommand(ROOM, PLAYER, NOW)).join();

        assertThat(pushedRefusal().roomNotFound()).isTrue();
    }

    @Test
    void a_player_who_left_the_room_screen_is_not_retried() {
        answer(RoomQuery.GetRoomQuery.class, CompletableFuture.completedFuture(null));
        when(subscriptions.isSubscribed(any())).thenReturn(false);

        service.enter(new EnterRoomCommand(ROOM, PLAYER, NOW)).join();

        verify(queryGateway).query(isA(RoomQuery.GetRoomQuery.class), any(ResponseType.class));
        verify(refusals, after(300).never()).refuse(any(), any(), any());
    }

    private RoomRefusal pushedRefusal() {
        ArgumentCaptor<RoomRefusal> captor = ArgumentCaptor.forClass(RoomRefusal.class);
        verify(refusals).refuse(eq(ROOM), eq(PLAYER), captor.capture());
        return captor.getValue();
    }

    private RoomCommand.EnterRoomCommand sentEnter() {
        ArgumentCaptor<RoomCommand.EnterRoomCommand> captor = ArgumentCaptor.forClass(RoomCommand.EnterRoomCommand.class);
        verify(commandGateway).send(captor.capture());
        return captor.getValue();
    }

    private void player() {
        PlayerProfile profile = new PlayerProfile(
                new com.joutio.player.domain.identifier.PlayerIdentifier("user-1"),
                new Pseudonym("Alice"),
                null,
                null,
                null,
                null,
                null,
                1);
        PlayerSettings settings = new PlayerSettings(
                new com.joutio.player.domain.identifier.PlayerIdentifier("user-1"),
                Language.FR,
                PlayerInterests.none(),
                false,
                null,
                1);
        answer(ProfileQuery.GetProfileQuery.class, CompletableFuture.completedFuture(profile));
        answer(ProfileQuery.GetProfileSettingsQuery.class, CompletableFuture.completedFuture(settings));
    }

    @SuppressWarnings("unchecked")
    private void answer(Class<?> query, CompletableFuture<?> result) {
        when(queryGateway.query(isA(query), any(ResponseType.class)))
                .thenReturn((CompletableFuture<Object>) result);
    }

    private void topic(TopicStatus status) {
        Topic topic = mock(Topic.class);
        when(topic.status()).thenReturn(status);
        answer(TopicQuery.GetTopicQuery.class, CompletableFuture.completedFuture(topic));
    }

    private void stubRoom() {
        answer(RoomQuery.GetRoomQuery.class, CompletableFuture.completedFuture(room()));
    }

    private static Room room() {
        return TestRooms.room("room-1", "user-1", null, "topic-1", RoomOrigin.SHARED, RoomStatus.WAITING_PLAYERS);
    }
}
