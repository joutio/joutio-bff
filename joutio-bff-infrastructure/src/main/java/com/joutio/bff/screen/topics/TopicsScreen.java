package com.joutio.bff.screen.topics;

import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.theme.domain.model.TopicCategory;

import java.util.List;

/**
 * L'écran Sujets.
 *
 * @param universes chaque univers et ses sujets, comptés avec la saisie et « Mes thèmes » mais sans les univers choisis
 *                  (puces et feuille Filtres), dans l'ordre des univers, zéro compris
 * @param topics    la page de sujets, restreinte aux univers choisis ; {@code totalElements} est le compteur
 *                  « Afficher N sujets »
 */
public record TopicsScreen(List<Universe> universes, SearchResponse<TopicItem> topics) {

    public record Universe(TopicCategory category, long count) {
    }
}
