package com.joutio.bff.report.domain.model;

import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** La question signalée, lue chez theme : son sujet et le créateur du sujet ({@code null} pour un sujet introuvable). */
public record ReportedQuestion(QuestionIdentifier questionId,
                               TopicIdentifier topicId,
                               @Nullable PlayerIdentifier topicCreatorId) implements ValueObject {
}
