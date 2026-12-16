package com.joutio.bff.session.application.entity;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.RoomChannel;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** L'entité interne Session a une identité stable et un ensemble de canaux. */
class SessionEntityTest {

    private static final SessionIdentifier S1 = new SessionIdentifier("s1");
    private static final SessionIdentifier S2 = new SessionIdentifier("s2");
    private static final RoomChannel ROOM = new RoomChannel(new RoomIdentifier("r1"));

    @Test
    void equality_is_based_on_the_identifier_only() {
        SessionEntity empty = new SessionEntity(S1);
        SessionEntity subscribed = new SessionEntity(S1, Set.of(ROOM));

        assertThat(empty).isEqualTo(subscribed);
        assertThat(empty.hashCode()).isEqualTo(subscribed.hashCode());
        assertThat(empty).isNotEqualTo(new SessionEntity(S2));
    }

    @Test
    void subscribing_and_unsubscribing_a_channel_are_idempotent_facts() {
        SessionEntity session = new SessionEntity(S1);

        session.subscribe(ROOM);
        session.subscribe(ROOM);
        assertThat(session.holds(ROOM)).isTrue();
        assertThat(session.channels()).containsExactly(ROOM);

        assertThat(session.unsubscribe(ROOM)).isTrue();
        assertThat(session.unsubscribe(ROOM)).isFalse();
        assertThat(session.channels()).isEmpty();
    }
}
