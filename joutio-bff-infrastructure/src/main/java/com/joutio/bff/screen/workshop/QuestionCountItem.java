package com.joutio.bff.screen.workshop;

import com.joutio.theme.domain.query.WorkshopTopic;

/** Les questions d'un sujet comptées à son plafond, et ce plafond (offre du créateur). */
public record QuestionCountItem(long count, int max) {

    public static QuestionCountItem of(WorkshopTopic workshop) {
        return new QuestionCountItem(workshop.countedQuestions(), workshop.maxQuestions());
    }
}
