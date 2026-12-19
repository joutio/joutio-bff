package com.joutio.bff.report.domain.model;

import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** Un signalement de question, lu pour son traitement par le gestionnaire du sujet. */
public record ReadQuestionReportQuery(QuestionReportIdentifier reportId) implements ValueObject {
}
