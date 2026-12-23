package com.joutio.bff.action.workshop;

import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corps de {@code PUT /api/questions/{questionId}/image} ; l'effacer est {@code DELETE}. */
public record UpdateQuestionImageRequest(@NotBlank @Size(max = MediaUrl.MAX_LENGTH) String url) {

    public QuestionCommand.UpdateQuestionImageCommand toCommand(QuestionIdentifier questionId,
                                                                PlayerIdentifier requesterId) {
        return new QuestionCommand.UpdateQuestionImageCommand(questionId, requesterId, new MediaUrl(url));
    }
}
