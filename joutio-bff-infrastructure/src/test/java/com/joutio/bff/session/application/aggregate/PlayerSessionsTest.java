package com.joutio.bff.session.application.aggregate;

import com.joutio.bff.session.application.entity.SessionEntity;
import com.joutio.bff.session.domain.event.ChannelSubscribed;
import com.joutio.bff.session.domain.event.ChannelUnsubscribed;
import com.joutio.bff.session.domain.event.SessionClosed;
import com.joutio.bff.session.domain.event.SessionOpened;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.MatchmakingChannel;
import com.joutio.bff.session.domain.model.RoomChannel;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Les faits d'un joueur et de ses sessions : ouverture, abonnement, désabonnement, fermeture. */
class PlayerSessionsTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final SessionIdentifier S1 = new SessionIdentifier("s1");
    private static final SessionIdentifier S2 = new SessionIdentifier("s2");
    private static final SessionChannel ROOM = new RoomChannel(new RoomIdentifier("r1"));
    private static final SessionChannel TICKET = new MatchmakingChannel(new MatchmakingIdentifier("k1"));

    private final PlayerSessions sessions = PlayerSessions.empty(PLAYER);

    @Test
    void a_new_player_has_no_session() {
        assertThat(sessions.hasSessions()).isFalse();
        assertThat(sessions.sessions()).isEmpty();
        assertThat(sessions.holds(ROOM)).isFalse();
    }

    @Test
    void opening_the_first_session_emits_session_opened() {
        List<DomainEvent> facts = sessions.open(S1);

        assertThat(facts).containsExactly(new SessionOpened(PLAYER, S1));
        assertThat(sessions.hasSessions()).isTrue();
        assertThat(sessions.sessions()).extracting(SessionEntity::getId).containsExactly(S1);
    }

    @Test
    void opening_the_same_session_twice_is_idempotent() {
        sessions.open(S1);

        assertThat(sessions.open(S1)).isEmpty();
        assertThat(sessions.sessions()).hasSize(1);
    }

    @Test
    void opening_a_second_session_emits_a_fact_for_each() {
        sessions.open(S1);

        assertThat(sessions.open(S2)).containsExactly(new SessionOpened(PLAYER, S2));
        assertThat(sessions.sessions()).hasSize(2);
    }

    @Test
    void subscribing_emits_channel_subscribed_and_holds_the_channel() {
        sessions.open(S1);

        assertThat(sessions.subscribe(S1, ROOM))
                .containsExactly(new ChannelSubscribed(PLAYER, S1, ROOM));
        assertThat(sessions.holds(ROOM)).isTrue();
    }

    @Test
    void subscribing_the_same_channel_twice_in_a_session_is_idempotent() {
        sessions.open(S1);
        sessions.subscribe(S1, ROOM);

        assertThat(sessions.subscribe(S1, ROOM)).isEmpty();
        assertThat(sessions.holds(ROOM)).isTrue();
    }

    @Test
    void subscribing_an_unknown_session_is_a_no_op() {
        assertThat(sessions.subscribe(S1, ROOM)).isEmpty();
        assertThat(sessions.holds(ROOM)).isFalse();
    }

    @Test
    void two_sessions_can_hold_the_same_channel() {
        sessions.open(S1);
        sessions.open(S2);

        assertThat(sessions.subscribe(S1, ROOM))
                .containsExactly(new ChannelSubscribed(PLAYER, S1, ROOM));
        assertThat(sessions.subscribe(S2, ROOM))
                .containsExactly(new ChannelSubscribed(PLAYER, S2, ROOM));

        assertThat(sessions.holds(ROOM)).isTrue();
    }

    @Test
    void unsubscribing_releases_only_the_sessions_channel() {
        sessions.open(S1);
        sessions.open(S2);
        sessions.subscribe(S1, ROOM);
        sessions.subscribe(S2, ROOM);

        assertThat(sessions.unsubscribe(S1, ROOM))
                .containsExactly(new ChannelUnsubscribed(PLAYER, S1, ROOM));
        assertThat(sessions.holds(ROOM)).isTrue();

        assertThat(sessions.unsubscribe(S2, ROOM))
                .containsExactly(new ChannelUnsubscribed(PLAYER, S2, ROOM));
        assertThat(sessions.holds(ROOM)).isFalse();
    }

    @Test
    void unsubscribing_an_unknown_session_or_channel_is_a_no_op() {
        sessions.open(S1);

        assertThat(sessions.unsubscribe(S2, ROOM)).isEmpty();
        assertThat(sessions.unsubscribe(S1, ROOM)).isEmpty();
    }

    @Test
    void closing_a_session_releases_the_channels_it_holds() {
        sessions.open(S1);
        sessions.subscribe(S1, ROOM);
        sessions.subscribe(S1, TICKET);

        assertThat(sessions.close(S1))
                .containsExactly(new SessionClosed(PLAYER, S1, Set.of(ROOM, TICKET)));
        assertThat(sessions.hasSessions()).isFalse();
        assertThat(sessions.holds(ROOM)).isFalse();
        assertThat(sessions.holds(TICKET)).isFalse();
    }

    @Test
    void closing_one_of_two_sessions_keeps_the_channel_held_by_the_other() {
        sessions.open(S1);
        sessions.open(S2);
        sessions.subscribe(S1, ROOM);
        sessions.subscribe(S2, ROOM);

        assertThat(sessions.close(S1))
                .containsExactly(new SessionClosed(PLAYER, S1, Set.of(ROOM)));
        assertThat(sessions.hasSessions()).isTrue();
        assertThat(sessions.holds(ROOM)).isTrue();
    }

    @Test
    void closing_an_unknown_session_is_a_no_op() {
        assertThat(sessions.close(S1)).isEmpty();
    }

    @Test
    void restore_rebuilds_the_sessions_and_their_channels() {
        PlayerSessions restored = PlayerSessions.restore(PLAYER,
                List.of(new SessionEntity(S1, Set.of(ROOM))));

        assertThat(restored.hasSessions()).isTrue();
        assertThat(restored.holds(ROOM)).isTrue();
        assertThat(restored.holds(TICKET)).isFalse();
        assertThat(restored.open(S1)).isEmpty();
    }

    @Test
    void channels_are_typed_by_their_business_resource() {
        sessions.open(S1);

        sessions.subscribe(S1, ROOM);
        sessions.subscribe(S1, TICKET);

        assertThat(sessions.holds(ROOM)).isTrue();
        assertThat(sessions.holds(TICKET)).isTrue();
        assertThat(sessions.holds(new RoomChannel(new RoomIdentifier("r2")))).isFalse();
    }
}
