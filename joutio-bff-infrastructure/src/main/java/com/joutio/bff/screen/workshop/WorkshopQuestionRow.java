package com.joutio.bff.screen.workshop;

import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.model.QuestionAction;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.WorkshopQuestion;

import java.util.Set;

/**
 * Une question dans la liste de l'atelier, énoncé dans la langue du lecteur (repli français).
 *
 * @param translated écrite aussi en anglais
 * @param mine       écrite par le lecteur
 * @param actions    ce que le lecteur peut en faire, jugé par theme
 */
public record WorkshopQuestionRow(String questionId,
                                  String text,
                                  QuestionStatus status,
                                  boolean translated,
                                  int openReports,
                                  boolean mine,
                                  Set<QuestionAction> actions) {

    public static WorkshopQuestionRow of(WorkshopQuestion workshop, String viewerId, Language language) {
        EditorQuestion question = workshop.question();
        return new WorkshopQuestionRow(
                question.questionId().value(),
                WorkshopQuestionView.textOf(question.contents(), language),
                question.status(),
                question.contents().in(Language.EN) != null,
                question.openReportCount(),
                question.creatorId().equals(new PlayerIdentifier(viewerId)),
                workshop.actions());
    }
}
