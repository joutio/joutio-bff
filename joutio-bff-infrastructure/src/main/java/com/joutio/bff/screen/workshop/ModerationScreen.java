package com.joutio.bff.screen.workshop;

import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;

import java.util.List;

/**
 * Modération : la page demandée des questions à valider, de la plus ancienne, et les questions signalées, de la plus
 * récemment signalée (100 au plus). Les compteurs des onglets sont {@code pending.totalElements} et la taille de
 * {@code reported}.
 */
public record ModerationScreen(SearchResponse<ModerationQuestionItem> pending,
                               List<ReportedQuestionItem> reported) {
}
