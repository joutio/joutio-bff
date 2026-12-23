package com.joutio.bff.screen.workshop;

import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.ModerationNote;
import com.joutio.theme.domain.model.QuestionAction;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.QuestionContents;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.model.QuestionSuspensionReason;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.WorkshopQuestion;
import org.jspecify.annotations.Nullable;

import java.util.Set;

/**
 * L'éditeur d'une question : ses contenus dans toutes ses langues, et ce que le lecteur peut en faire.
 *
 * @param actions ce que le lecteur peut faire de la question, jugé par theme (gel du sujet compris)
 * @param frozen  sujet gelé : l'éditeur l'annonce
 */
public record QuestionEditorScreen(String questionId,
                                   QuestionContents contents,
                                   QuestionChoice correctAnswer,
                                   @Nullable String imageUrl,
                                   QuestionStatus status,
                                   @Nullable String rejectionReason,
                                   @Nullable QuestionSuspensionReason suspensionReason,
                                   Set<QuestionAction> actions,
                                   boolean frozen) {

    public static QuestionEditorScreen of(WorkshopQuestion workshop, boolean frozen) {
        EditorQuestion question = workshop.question();
        return new QuestionEditorScreen(
                question.questionId().value(),
                question.contents(),
                question.correctAnswer(),
                urlOf(question.imageUrl()),
                question.status(),
                noteOf(question.rejectionReason()),
                question.suspensionReason(),
                workshop.actions(),
                frozen);
    }

    private static @Nullable String urlOf(@Nullable MediaUrl url) {
        if (url == null) {
            return null;
        }
        return url.value();
    }

    private static @Nullable String noteOf(@Nullable ModerationNote note) {
        if (note == null) {
            return null;
        }
        return note.value();
    }
}
