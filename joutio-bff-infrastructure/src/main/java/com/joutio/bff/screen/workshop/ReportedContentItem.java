package com.joutio.bff.screen.workshop;

import com.joutio.theme.domain.model.QuestionChoice;

/** La question telle que le joueur l'a signalée, quand elle a changé depuis. */
public record ReportedContentItem(WorkshopQuestionView question, QuestionChoice correctAnswer) {
}
