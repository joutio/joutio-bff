package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.Requester;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/** Corps de {@code update-question-correct-answer}. */
public record UpdateQuestionCorrectAnswerRequest(@NotBlank String questionId, @NotNull QuestionChoice correctAnswer) {

    public QuestionCommand.UpdateQuestionCorrectAnswerCommand toCommand(Requester requester) {
        return new QuestionCommand.UpdateQuestionCorrectAnswerCommand(
                new QuestionIdentifier(questionId),
                requester,
                correctAnswer,
                Instant.now());
    }
}
