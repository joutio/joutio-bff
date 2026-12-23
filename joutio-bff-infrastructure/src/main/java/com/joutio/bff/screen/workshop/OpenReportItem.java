package com.joutio.bff.screen.workshop;

import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.model.QuestionReportReason;
import com.joutio.theme.domain.model.ReportComment;
import com.joutio.theme.domain.query.TeamQuestionReport;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Set;

/** Un signalement ouvert : ses motifs, le commentaire du joueur, la langue dans laquelle il a joué la question. */
public record OpenReportItem(String reportId,
                             Set<QuestionReportReason> reasons,
                             @Nullable String comment,
                             Language language,
                             Instant createdAt) {

    public static OpenReportItem of(TeamQuestionReport report) {
        return new OpenReportItem(report.reportId().value(), report.reasons().values(), commentOf(report.comment()),
                report.language(), report.createdAt());
    }

    private static @Nullable String commentOf(@Nullable ReportComment comment) {
        if (comment == null) {
            return null;
        }
        return comment.value();
    }
}
