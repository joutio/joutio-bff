package com.joutio.bff.screen.workshop;

import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;

import java.util.List;

/**
 * Accueil › Création : les plafonds du joueur, les sujets qui l'attendent, et la page demandée de ses sujets, du plus
 * récemment modifié.
 */
public record WorkshopScreen(CreationQuotaItem quota,
                             List<WorkshopTopicItem> todo,
                             SearchResponse<WorkshopTopicItem> topics) {
}
