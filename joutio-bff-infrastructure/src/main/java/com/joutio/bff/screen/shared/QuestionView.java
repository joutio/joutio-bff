package com.joutio.bff.screen.shared;

import com.joutio.game.domain.model.Choice;
import com.joutio.game.domain.model.ImageAlt;
import com.joutio.game.domain.model.MediaUrl;
import com.joutio.game.domain.model.QuestionContent;
import com.joutio.game.domain.model.QuestionDifficulty;
import com.joutio.game.domain.query.GameRound;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Map;
import java.util.Objects;

/**
 * La question d'une manche telle qu'un écran la montre, dans la langue du joueur : à défaut le français, puis la
 * première langue servie.
 *
 * @param answers une réponse par choix
 */
public record QuestionView(String questionId,
                           String text,
                           Map<Choice, String> answers,
                           @Nullable String imageUrl,
                           @Nullable String imageAlt,
                           @Nullable QuestionDifficulty difficulty) {

    public static QuestionView of(GameRound round, Language language) {
        QuestionContent content = contentIn(round, language);
        return new QuestionView(
                round.questionId().value(),
                content.text().value(),
                content.answers().values(),
                urlOf(round.imageUrl()),
                altOf(content.imageAlt()),
                round.difficulty());
    }

    private static QuestionContent contentIn(GameRound round, Language language) {
        QuestionContent content = round.translations().in(language);
        if (content == null) {
            content = round.translations().in(Language.FR);
        }
        if (content == null) {
            content = Arrays.stream(Language.values())
                    .map(round.translations()::in)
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
