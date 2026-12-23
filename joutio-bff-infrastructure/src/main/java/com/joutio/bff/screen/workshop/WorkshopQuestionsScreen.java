package com.joutio.bff.screen.workshop;

import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.theme.domain.model.TopicAction;
import com.joutio.theme.domain.model.TopicStatus;

import java.util.Set;

/**
 * Questions : le statut du sujet, ce que le lecteur peut en faire ({@code ADD_QUESTION}), ses questions comptées au
 * plafond, et la page demandée des questions que le lecteur voit (toutes pour qui gère, les siennes pour un rédacteur).
 */
public record WorkshopQuestionsScreen(TopicStatus status,
                                      Set<TopicAction> actions,
                                      QuestionCountItem questions,
                                      SearchResponse<WorkshopQuestionRow> page) {
}
