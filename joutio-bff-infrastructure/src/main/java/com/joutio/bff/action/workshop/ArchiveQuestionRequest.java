package com.joutio.bff.action.workshop;

import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.ModerationNote;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** Corps de {@code PUT /api/questions/{questionId}/archive} : une note facultative ; la restaurer est {@code DELETE}. */
public record ArchiveQuestionRequest(@Nullable @Size(max = ModerationNote.MAX_LENGTH) String note) {

    public QuestionCommand.ArchiveQuestionCommand toCommand(QuestionIdentifier questionId,
                                                            PlayerIdentifier requesterId) {
        return new QuestionCommand.ArchiveQuestionCommand(questionId, requesterId,
                OptionalTextRules.of(note, ModerationNote::new));
    }
}
