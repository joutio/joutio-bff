package com.joutio.bff.screen.leaderboard;

import com.joutio.bff.screen.shared.LeaderboardRowItem;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.leaderboard.domain.model.LeaderboardScope;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.jspecify.annotations.Nullable;

import java.time.YearMonth;

/**
 * Tous les classements d'un sujet.
 *
 * @param month            le mois montré ({@code AAAA-MM}), {@code null} depuis toujours
 * @param country          le pays déclaré du joueur (ISO 3166-1 alpha-2) : la portée « Pays » s'affiche, à son nom ;
 *                         {@code null} sans pays
 * @param rows             la page, chaque ligne avec son rang dans la portée (la première porte le podium)
 * @param me               la ligne du joueur, même hors de la page ; {@code null} sans XP sur la période
 */
public record LeaderboardScreen(TopicItem topic,
                                LeaderboardHorizon period,
                                @Nullable YearMonth month,
                                LeaderboardScope scope,
                                @Nullable String country,
                                SearchResponse<LeaderboardRowItem> rows,
                                @Nullable LeaderboardRowItem me) {
}
