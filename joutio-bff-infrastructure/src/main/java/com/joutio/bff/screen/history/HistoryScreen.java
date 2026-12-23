package com.joutio.bff.screen.history;

import com.joutio.bff.screen.shared.MatchItem;
import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.jspecify.annotations.Nullable;

/**
 * Toutes les parties du joueur : la page demandée après filtres (son total compris), et ce que les filtres désignent,
 * pour l'en-tête.
 *
 * @param opponent l'adversaire filtré, {@code null} sans filtre ou si son compte n'existe plus
 * @param topic    le sujet filtré, {@code null} sans filtre ou s'il n'existe plus
 */
public record HistoryScreen(SearchResponse<MatchItem> matches,
                            @Nullable PlayerCard opponent,
                            @Nullable TopicItem topic) {
}
