package com.joutio.bff.action.workshop;

import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.ImageAlt;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.QuestionText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Corps de {@code PUT /api/questions/{questionId}/contents/{language}} : le contenu de la langue, ajouté ou remplacé. */
public record UpdateQuestionContentRequest(@NotBlank @Size(max = QuestionText.MAX_LENGTH) String text,
                                           @NotNull @Size(min = 4, max = 4) Map<QuestionChoice, @NotBlank String> answers,
                                           @Nullable @Size(max = ImageAlt.MAX_LENGTH) String imageAlt) {

    public QuestionCommand.UpdateQuestionContentCommand toCommand(QuestionIdentifier questionId, Language language,
                                                                  PlayerIdentifier requesterId) {
        return new QuestionCommand.UpdateQuestionContentCommand(questionId, requesterId,
                new QuestionContentInput(text, answers, imageAlt).toContent(language));
    }
}
