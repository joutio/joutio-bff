package com.joutio.bff.screen.workshop;

import com.joutio.theme.domain.model.QuestionReportStatus;
import com.joutio.theme.domain.query.TeamQuestionReport;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Les signalements déjà traités de la question.
 *
 * @param lastOutcome {@code RESOLVED} (question corrigée) ou {@code DISMISSED} (signalement écarté), du plus récent
 */
public record ReportHistoryItem(int closedCount, QuestionReportStatus lastOutcome, Instant lastReviewedAt) {

    /** L'historique de ces signalements, {@code null} si aucun n'est traité. */
    public static @Nullable ReportHistoryItem of(List<TeamQuestionReport> reports) {
        List<TeamQuestionReport> closed = reports.stream()
                .filter(report -> report.status() != QuestionReportStatus.OPEN && report.reviewedAt() != null)
                .toList();
        return closed.stream()
                .max(Comparator.comparing(report -> Objects.requireNonNull(report.reviewedAt())))
                .map(last -> new ReportHistoryItem(closed.size(), last.status(),
                        Objects.requireNonNull(last.reviewedAt())))
                .orElse(null);
    }
}
