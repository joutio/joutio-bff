package com.joutio.bff.action.workshop;

import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.QuestionChoice;
import jakarta.validation.constraints.NotNull;

/** Corps de {@code PUT /api/questions/{questionId}/correct-answer}. */
public record UpdateQuestionCorrectAnswerRequest(@NotNull QuestionChoice correctAnswer) {

    public QuestionCommand.UpdateQuestionCorrectAnswerCommand toCommand(QuestionIdentifier questionId,
                                                                        PlayerIdentifier requesterId) {
        return new QuestionCommand.UpdateQuestionCorrectAnswerCommand(questionId, requesterId, correctAnswer);
    }
}
