package com.joutio.bff.screen.workshop;

import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.ImageAlt;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.QuestionContent;
import com.joutio.theme.domain.model.QuestionContents;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Map;
import java.util.Objects;

/**
 * Une question de l'atelier telle qu'un écran la montre, dans la langue du lecteur : à défaut le français, puis la
 * première langue écrite.
 *
 * @param answers une réponse par choix
 */
public record WorkshopQuestionView(String questionId,
                                   String text,
                                   Map<QuestionChoice, String> answers,
                                   @Nullable String imageUrl,
                                   @Nullable String imageAlt) {

    public static WorkshopQuestionView of(QuestionIdentifier questionId, QuestionContents contents,
                                          @Nullable MediaUrl imageUrl, Language language) {
        QuestionContent content = contentIn(contents, language);
        return new WorkshopQuestionView(questionId.value(), content.text().value(), content.answers().values(),
                urlOf(imageUrl), altOf(content.imageAlt()));
    }

    /** L'énoncé dans la langue du lecteur, à défaut le français, puis la première langue écrite. */
    public static String textOf(QuestionContents contents, Language language) {
        return contentIn(contents, language).text().value();
    }

    private static QuestionContent contentIn(QuestionContents contents, Language language) {
        QuestionContent content = contents.in(language);
        if (content == null) {
            content = contents.in(Language.FR);
        }
        if (content == null) {
            content = Arrays.stream(Language.values())
                    .map(contents::in)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElseThrow();
        }
        return content;
    }

    private static @Nullable String urlOf(@Nullable MediaUrl url) {
        if (url == null) {
            return null;
        }
        return url.value();
    }

    private static @Nullable String altOf(@Nullable ImageAlt alt) {
        if (alt == null) {
            return null;
        }
        return alt.value();
    }
}
