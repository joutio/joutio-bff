package com.joutio.bff.infrastructure.in.api.request;

import com.joutio.bff.application.problem.BffError;
import com.joutio.bff.application.problem.BffProblem;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LeaderboardMonthTest {

    @Test
    void blank_isNull() {
        assertNull(LeaderboardMonth.validate(null));
        assertNull(LeaderboardMonth.validate(" "));
    }

    @Test
    void valid_month_isTrimmed() {
        assertEquals(java.time.YearMonth.of(2026, 8), LeaderboardMonth.validate(" 2026-08 "));
    }

    @Test
    void invalid_month_isRejected() {
        assertThat(assertThrows(BffProblem.class, () -> LeaderboardMonth.validate("2026-13")).error())
                .isEqualTo(BffError.INVALID_REQUEST_PARAMETER);
        assertThat(assertThrows(BffProblem.class, () -> LeaderboardMonth.validate("2026-8")).error())
                .isEqualTo(BffError.INVALID_REQUEST_PARAMETER);
        assertThat(assertThrows(BffProblem.class, () -> LeaderboardMonth.validate("août")).error())
                .isEqualTo(BffError.INVALID_REQUEST_PARAMETER);
    }
}
