package com.joutio.bff.report.domain.model;

import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.QuestionReportSnapshot;
import org.jmolecules.ddd.types.ValueObject;

/** Une manche d'une partie : la question jouée et son contenu tel qu'il a été figé dans la manche. */
public record PlayedRound(QuestionIdentifier questionId, QuestionReportSnapshot question) implements ValueObject {

    public boolean asked(QuestionIdentifier candidate) {
        return questionId.equals(candidate);
    }
}
