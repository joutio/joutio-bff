package com.joutio.bff.screen.streak;

import com.joutio.bff.shared.domain.exception.BffProblem;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** La fenêtre du calendrier : un an au plus, dans l'ordre. */
class ActivityWindowTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);

    @Test
    void a_window_without_start_spans_365_days_up_to_its_end() {
        ActivityWindow window = ActivityWindow.of(null, TODAY.minusDays(10), TODAY);

        assertThat(window.to()).isEqualTo(TODAY.minusDays(10));
        assertThat(window.from()).isEqualTo(TODAY.minusDays(374));
    }

    @Test
    void a_reversed_or_too_long_window_is_refused() {
        assertThatThrownBy(() -> ActivityWindow.of(TODAY, TODAY.minusDays(1), TODAY)).isInstanceOf(BffProblem.class);
        assertThatThrownBy(() -> ActivityWindow.of(TODAY.minusDays(400), TODAY, TODAY)).isInstanceOf(BffProblem.class);
    }
}
