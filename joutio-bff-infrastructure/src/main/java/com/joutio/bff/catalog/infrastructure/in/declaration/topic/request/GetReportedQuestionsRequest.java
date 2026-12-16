package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.query.QuestionReportQuery;
import jakarta.validation.constraints.NotBlank;

/** Paramètres de {@code reported-questions} : le sujet dont l'équipe lit les questions signalées. */
public record GetReportedQuestionsRequest(@NotBlank String topicId) {

    public QuestionReportQuery.GetReportedQuestionsQuery toQuery(SessionPlayer player) {
        return new QuestionReportQuery.GetReportedQuestionsQuery(
                new PlayerIdentifier(player.userId().value()),
                new TopicIdentifier(topicId));
    }
}
