package com.joutio.bff.admin.question;

import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.ModerationNote;
import com.joutio.theme.domain.model.QuestionSuspensionReason;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** Corps de {@code PUT /api/admin/questions/{questionId}/suspension} : une suspension manuelle, avec une note. */
public record SuspendQuestionRequest(@Nullable @Size(max = ModerationNote.MAX_LENGTH) String note) {

    public QuestionCommand.SuspendQuestionCommand toCommand(QuestionIdentifier questionId, PlayerIdentifier adminId) {
        return new QuestionCommand.SuspendQuestionCommand(
                questionId,
                adminId,
                QuestionSuspensionReason.MANUAL,
                OptionalTextRules.of(note, ModerationNote::new),
                null);
    }
}
