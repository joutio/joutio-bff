package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.bff.topic.domain.model.MediaUrlRules;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.Requester;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Corps de {@code update-question-image} : {@code imageUrl} absente ou vide efface l'image. */
public record UpdateQuestionImageRequest(@NotBlank String questionId,
                                         @Nullable @Size(max = MediaUrl.MAX_LENGTH) String imageUrl) {

    public QuestionCommand.UpdateQuestionImageCommand toCommand(Requester requester) {
        return new QuestionCommand.UpdateQuestionImageCommand(
                new QuestionIdentifier(questionId),
                requester,
                MediaUrlRules.of(imageUrl),
                Instant.now());
    }
}
