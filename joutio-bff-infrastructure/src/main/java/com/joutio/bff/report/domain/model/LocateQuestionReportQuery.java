package com.joutio.bff.report.domain.model;

import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Objects;

/** Où se trouve un signalement de question ({@code question-report-location}). */
public record LocateQuestionReportQuery(QuestionReportIdentifier reportId) implements ValueObject {

    public LocateQuestionReportQuery {
        Objects.requireNonNull(reportId);
    }
}
