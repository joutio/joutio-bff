package com.joutio.bff.action.workshop;

import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.model.ImageAlt;
import com.joutio.theme.domain.model.QuestionAnswers;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.QuestionContent;
import com.joutio.theme.domain.model.QuestionText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Le contenu d'une langue, une partie d'un corps : l'énoncé, une réponse par choix (A-D) et la description facultative
 * de l'image (lecteurs d'écran). La bonne réponse est portée par la question.
 */
public record QuestionContentInput(@NotBlank @Size(max = QuestionText.MAX_LENGTH) String text,
                                   @NotNull @Size(min = 4, max = 4) Map<QuestionChoice, @NotBlank String> answers,
                                   @Nullable @Size(max = ImageAlt.MAX_LENGTH) String imageAlt) {

    public QuestionContent toContent(Language language) {
        return new QuestionContent(language, new QuestionText(text), new QuestionAnswers(answers),
                OptionalTextRules.of(imageAlt, ImageAlt::new));
    }
}
