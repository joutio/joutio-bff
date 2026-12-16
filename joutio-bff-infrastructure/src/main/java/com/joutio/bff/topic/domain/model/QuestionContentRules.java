package com.joutio.bff.topic.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.model.ImageAlt;
import com.joutio.theme.domain.model.QuestionAnswers;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.QuestionContent;
import com.joutio.theme.domain.model.QuestionContents;
import com.joutio.theme.domain.model.QuestionText;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Les contenus saisis d'une question : une réponse par choix, un contenu par langue ({@code 400} sinon). */
public final class QuestionContentRules {

    private QuestionContentRules() {
    }

    /** Le contenu d'une langue : texte, quatre réponses distinctes, description facultative de l'image. */
    public static QuestionContent content(Language language,
                                          String text,
                                          List<QuestionAnswerDraft> answers,
                                          @Nullable String imageAlt) {
        Map<QuestionChoice, String> values = new EnumMap<>(QuestionChoice.class);
        for (QuestionAnswerDraft answer : answers) {
            if (values.put(answer.choice(), answer.text()) != null) {
                throw BffError.INVALID_QUESTION_REQUEST.problem("Duplicate answer choice " + answer.choice());
            }
        }
        return new QuestionContent(
                language,
                new QuestionText(text),
                new QuestionAnswers(values),
                OptionalTextRules.of(imageAlt, ImageAlt::new));
    }

    /** Les contenus d'une question, un seul par langue. */
    public static QuestionContents contents(List<QuestionContent> contents) {
        Map<Language, QuestionContent> values = new EnumMap<>(Language.class);
        for (QuestionContent content : contents) {
            if (values.putIfAbsent(content.language(), content) != null) {
                throw BffError.INVALID_QUESTION_REQUEST.problem("Duplicate content for language " + content.language());
            }
        }
        return new QuestionContents(values);
    }
}
