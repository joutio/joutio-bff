package com.joutio.bff.screen.workshop;

import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.model.QuestionAction;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.WorkshopQuestion;

import java.util.Set;

/** Une question à valider : son contenu, sa bonne réponse, et ce que le modérateur peut en faire. */
public record ModerationQuestionItem(WorkshopQuestionView question,
                                     QuestionChoice correctAnswer,
                                     boolean mine,
                                     Set<QuestionAction> actions) {

    public static ModerationQuestionItem of(WorkshopQuestion workshop, String viewerId, Language language) {
        EditorQuestion question = workshop.question();
        return new ModerationQuestionItem(
                WorkshopQuestionView.of(question.questionId(), question.contents(), question.imageUrl(), language),
                question.correctAnswer(),
                question.creatorId().equals(new PlayerIdentifier(viewerId)),
                workshop.actions());
    }
}
