package com.joutio.bff.session.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.shared.domain.exception.BffProblem;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Un canal de session est le nom d'un canal de présence ; la grâce d'une session déconnectée est de 10 s. */
class SessionChannelTest {

    @Test
    void a_session_channel_is_a_presence_channel() {
        assertThat(new SessionChannel("/topic/rooms/r1/presence").value()).isEqualTo("/topic/rooms/r1/presence");
    }

    @Test
    void another_name_is_refused() {
        assertThatThrownBy(() -> new SessionChannel("/topic/queries/topic/t1"))
                .isInstanceOfSatisfying(BffProblem.class,
                        problem -> assertThat(problem.error()).isEqualTo(BffError.INVALID_SESSION_CHANNEL));
        assertThatThrownBy(() -> new SessionChannel("/presence")).isInstanceOf(BffProblem.class);
        assertThatThrownBy(() -> new SessionChannel(null)).isInstanceOf(BffProblem.class);
    }

    @Test
    void the_grace_elapses_after_ten_seconds() {
        Instant disconnectedAt = Instant.parse("2026-12-19T10:00:00Z");

        assertThat(SessionRules.graceElapsed(disconnectedAt, disconnectedAt.plusSeconds(9))).isFalse();
        assertThat(SessionRules.graceElapsed(disconnectedAt, disconnectedAt.plusSeconds(10))).isTrue();
    }
}
