package com.joutio.bff.moderation.infrastructure.in.declaration.request;

import com.joutio.bff.catalog.domain.model.ModerationNoteRules;
import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.ModerationNote;
import com.joutio.theme.domain.model.QuestionSuspensionReason;
import com.joutio.theme.domain.model.Requester;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Corps de {@code suspend-question} : une suspension manuelle, avec une note facultative. */
public record SuspendQuestionRequest(@NotBlank String questionId,
                                     @Nullable @Size(max = ModerationNote.MAX_LENGTH) String note) {

    /** L'administrateur agit en staff. */
    public QuestionCommand.SuspendQuestionCommand toCommand(SessionPlayer admin) {
        return new QuestionCommand.SuspendQuestionCommand(
                new QuestionIdentifier(questionId),
                Requester.staff(new PlayerIdentifier(admin.userId().value())),
                QuestionSuspensionReason.MANUAL,
                ModerationNoteRules.topicNote(note),
                null,
                Instant.now());
    }
}
