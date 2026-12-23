package com.joutio.bff.screen.workshop;

import com.joutio.theme.domain.model.QuestionReportReason;
import com.joutio.theme.domain.query.TeamQuestionReport;

import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Un motif de signalement et le nombre de signalements qui le citent. */
public record ReasonCountItem(QuestionReportReason reason, int count) {

    /** Les motifs de ces signalements, du plus cité, puis dans l'ordre du catalogue. */
    public static List<ReasonCountItem> of(Collection<TeamQuestionReport> reports) {
        Map<QuestionReportReason, Integer> counts = new EnumMap<>(QuestionReportReason.class);
        for (TeamQuestionReport report : reports) {
            for (QuestionReportReason reason : report.reasons().values()) {
                counts.merge(reason, 1, Integer::sum);
            }
        }
        return counts.entrySet().stream()
                .map(entry -> new ReasonCountItem(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparingInt(ReasonCountItem::count).reversed()
                        .thenComparing(ReasonCountItem::reason))
                .toList();
    }
}
