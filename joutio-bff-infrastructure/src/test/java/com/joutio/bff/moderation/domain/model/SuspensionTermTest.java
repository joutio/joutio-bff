package com.joutio.bff.moderation.domain.model;

import com.joutio.bff.shared.domain.exception.BffProblem;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SuspensionTermTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");

    @Test
    void a_temporary_suspension_ends_after_its_duration() {
        SuspensionTerm term = new SuspensionTerm(false, 48);

        assertThat(term.endFrom(NOW)).isEqualTo(NOW.plus(Duration.ofHours(48)));
    }

    @Test
    void a_permanent_suspension_has_no_end() {
        assertThat(new SuspensionTerm(true, null).endFrom(NOW)).isNull();
    }

    @Test
    void an_inconsistent_duration_is_refused() {
        assertThatThrownBy(() -> new SuspensionTerm(true, 24)).isInstanceOf(BffProblem.class);
        assertThatThrownBy(() -> new SuspensionTerm(false, null)).isInstanceOf(BffProblem.class);
        assertThatThrownBy(() -> new SuspensionTerm(false, 0)).isInstanceOf(BffProblem.class);
        assertThatThrownBy(() -> new SuspensionTerm(false, SuspensionTerm.MAX_SUSPENSION_HOURS + 1))
                .isInstanceOf(BffProblem.class);
    }
}
