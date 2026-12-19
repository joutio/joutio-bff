package com.joutio.bff.topic.domain.model;

import com.joutio.theme.domain.model.QuestionChoice;
import org.jmolecules.ddd.types.ValueObject;

/** Une des quatre réponses saisies pour un contenu de question : son choix (A-D) et son texte. */
public record QuestionAnswerDraft(QuestionChoice choice, String text) implements ValueObject {

}
