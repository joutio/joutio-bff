package com.joutio.bff.infrastructure.in.api.request;

import com.joutio.bff.application.problem.BffError;

import java.time.YearMonth;
import java.util.regex.Pattern;

/**
 * Validation du paramètre {@code month} des classements mensuels ({@code YYYY-MM}).
 */
public final class LeaderboardMonth {

    private static final Pattern FORMAT = Pattern.compile("\\d{4}-(0[1-9]|1[0-2])");

    private LeaderboardMonth() {
    }

    /**
     * @return le mois, ou {@code null} si absent (le mois courant).
     * @throws com.joutio.bff.application.problem.BffProblem {@code INVALID_REQUEST_PARAMETER} si le format n'est pas {@code YYYY-MM}.
     */
    public static YearMonth validate(String month) {
        if (month == null || month.isBlank()) {
            return null;
        }
        String normalized = month.trim();
        if (!FORMAT.matcher(normalized).matches()) {
            throw BffError.INVALID_REQUEST_PARAMETER.problem("month must use the YYYY-MM format")
                    .with("parameter", "month");
        }
        return YearMonth.parse(normalized);
    }
}
