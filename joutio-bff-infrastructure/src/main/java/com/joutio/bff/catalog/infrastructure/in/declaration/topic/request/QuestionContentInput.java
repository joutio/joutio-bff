package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.bff.topic.domain.model.QuestionAnswerDraft;
import com.joutio.bff.topic.domain.model.QuestionContentRules;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.model.ImageAlt;
import com.joutio.theme.domain.model.QuestionContent;
import com.joutio.theme.domain.model.QuestionText;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Contenu localisé d'une question, une partie d'un corps : texte, 4 réponses (choix A-D) et description facultative
 * de l'image (lecteurs d'écran). Le choix correct est porté par la question, pas par le contenu.
 */
public record QuestionContentInput(
        @NotNull Language language,
        @NotBlank @Size(max = QuestionText.MAX_LENGTH) String text,
        @NotEmpty @Size(min = 4, max = 4) @Valid List<QuestionAnswerInput> answers,
        @Nullable @Size(max = ImageAlt.MAX_LENGTH) String imageAlt
) {

    /** Le contenu de cette langue ; des réponses répétées sont refusées par {@link QuestionContentRules}. */
    public QuestionContent toContent() {
        List<QuestionAnswerDraft> drafts = answers.stream()
                .map(QuestionAnswerInput::toDraft)
                .toList();
        return QuestionContentRules.content(language, text, drafts, imageAlt);
    }
}
