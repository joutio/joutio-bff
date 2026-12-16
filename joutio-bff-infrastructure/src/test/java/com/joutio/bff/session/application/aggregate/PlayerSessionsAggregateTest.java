package com.joutio.bff.session.application.aggregate;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.PlayerSession;
import com.joutio.bff.session.domain.model.PlayerSessionsSnapshot;
import com.joutio.bff.session.domain.model.PresenceSignal;
import com.joutio.bff.session.domain.model.SessionInstance;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** La première session d'une portée fait entrer, la dernière fait sortir ; chaque portée vidée sort une fois. */
class PlayerSessionsAggregateTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final RoomIdentifier ROOM = new RoomIdentifier("room-1");
    private static final RoomIdentifier OTHER_ROOM = new RoomIdentifier("room-2");
    private static final SessionIdentifier S1 = new SessionIdentifier("s1");
    private static final SessionIdentifier S2 = new SessionIdentifier("s2");
    private static final SessionInstance POD = new SessionInstance("joutio-bff:pod-1");
    private static final SessionInstance OTHER_POD = new SessionInstance("joutio-bff:pod-2");

    @Test
    void the_first_connection_puts_the_player_online() {
        PlayerSessionsAggregate sessions = empty();

        assertThat(sessions.open(S1, POD, NOW)).containsExactly(PresenceSignal.online());
        assertThat(sessions.open(S2, POD, NOW)).isEmpty();
    }

    @Test
    void reopening_the_same_session_counts_once() {
        PlayerSessionsAggregate sessions = empty();
        sessions.open(S1, POD, NOW);

        assertThat(sessions.open(S1, POD, NOW)).isEmpty();
        assertThat(sessions.snapshot().sessions()).hasSize(1);
    }

    @Test
    void the_last_connection_puts_the_player_offline() {
        PlayerSessionsAggregate sessions = empty();
        sessions.open(S1, POD, NOW);
        sessions.open(S2, POD, NOW);

        assertThat(sessions.close(S1)).isEmpty();
        assertThat(sessions.close(S2)).containsExactly(PresenceSignal.offline());
    }

    @Test
    void a_room_is_entered_by_its_first_session_and_left_by_its_last() {
        PlayerSessionsAggregate sessions = empty();

        assertThat(sessions.enterRoom(S1, ROOM, POD, NOW)).containsExactly(PresenceSignal.roomEntered(ROOM));
        assertThat(sessions.enterRoom(S2, ROOM, POD, NOW)).isEmpty();
        assertThat(sessions.leaveRoom(S1, ROOM)).isEmpty();
        assertThat(sessions.leaveRoom(S2, ROOM))
                .containsExactly(PresenceSignal.roomLeft(ROOM, RoomLeaveReason.LEFT));
    }

    @Test
    void a_closed_connection_leaves_its_rooms_offline_and_goes_offline() {
        PlayerSessionsAggregate sessions = empty();
        sessions.open(S1, POD, NOW);
        sessions.enterRoom(S1, ROOM, POD, NOW);
        sessions.enterRoom(S1, OTHER_ROOM, POD, NOW);

        List<PresenceSignal> signals = sessions.close(S1);

        assertThat(signals).containsExactlyInAnyOrder(
                PresenceSignal.offline(),
                PresenceSignal.roomLeft(ROOM, RoomLeaveReason.OFFLINE),
                PresenceSignal.roomLeft(OTHER_ROOM, RoomLeaveReason.OFFLINE));
        assertThat(sessions.snapshot().sessions()).isEmpty();
    }

    @Test
    void an_abandoned_room_no_longer_counts_and_signals_nothing() {
        PlayerSessionsAggregate sessions = empty();
        sessions.enterRoom(S1, ROOM, POD, NOW);

        sessions.abandonRoom(S1, ROOM);

        assertThat(sessions.snapshot().sessions()).isEmpty();
        assertThat(sessions.close(S1)).isEmpty();
    }

    @Test
    void stale_sessions_close_offline_and_fresh_ones_stay() {
        Instant stale = NOW.minusSeconds(120);
        PlayerSessionsAggregate sessions = PlayerSessionsAggregate.from(new PlayerSessionsSnapshot(PLAYER, List.of(
                new PlayerSession(S1, null, OTHER_POD, stale),
                new PlayerSession(S2, null, POD, NOW))));

        assertThat(sessions.closeStale(NOW.minusSeconds(90))).isEmpty();
        assertThat(sessions.snapshot().sessions()).extracting(PlayerSession::sessionId).containsExactly(S2);
    }

    @Test
    void an_instance_closes_only_its_own_sessions() {
        PlayerSessionsAggregate sessions = PlayerSessionsAggregate.from(new PlayerSessionsSnapshot(PLAYER, List.of(
                new PlayerSession(S1, null, POD, NOW),
                new PlayerSession(S2, null, OTHER_POD, NOW))));

        assertThat(sessions.closeLeftBy(POD, NOW.plusSeconds(1))).isEmpty();
        assertThat(sessions.closeLeftBy(OTHER_POD, NOW.plusSeconds(1))).containsExactly(PresenceSignal.offline());
    }

    private static PlayerSessionsAggregate empty() {
        return PlayerSessionsAggregate.from(new PlayerSessionsSnapshot(PLAYER, List.of()));
    }
}
