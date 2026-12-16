package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.bff.catalog.domain.model.ModerationNoteRules;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.ModerationNote;
import com.joutio.theme.domain.model.Requester;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Corps de {@code restore-question} : la question, avec une note facultative. */
public record RestoreQuestionRequest(@NotBlank String questionId,
                                     @Nullable @Size(max = ModerationNote.MAX_LENGTH) String note) {

    public QuestionCommand.RestoreQuestionCommand toCommand(Requester requester) {
        return new QuestionCommand.RestoreQuestionCommand(
                new QuestionIdentifier(questionId),
                requester,
                ModerationNoteRules.topicNote(note),
                Instant.now());
    }
}
