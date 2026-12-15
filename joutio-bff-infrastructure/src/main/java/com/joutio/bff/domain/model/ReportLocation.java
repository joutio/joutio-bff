package com.joutio.bff.domain.model;

import org.jmolecules.ddd.types.ValueObject;
/** Le sujet et la question d'un signalement (lien d'une notification). */
public record ReportLocation(String topicId, String questionId) implements ValueObject {
}
