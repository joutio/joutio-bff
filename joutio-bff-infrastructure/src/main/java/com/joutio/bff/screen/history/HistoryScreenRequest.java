package com.joutio.bff.screen.history;

import com.joutio.game.domain.model.PlayerType;
import com.joutio.game.domain.query.GameOutcome;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/**
 * Paramètres de Toutes les parties : filtres facultatifs (adversaire, sujet, type d'adversaire, issue vue du joueur),
 * tri (les plus récentes d'abord par défaut), page et taille ({@link com.joutio.bff.screen.shared.ScreenPages}, 50 au
 * plus).
 */
public record HistoryScreenRequest(@Nullable String opponentId,
                                   @Nullable String topicId,
                                   @Nullable PlayerType opponentType,
                                   @Nullable GameOutcome outcome,
                                   @Nullable HistorySort sort,
                                   @Nullable @Min(0) Integer page,
                                   @Nullable @Min(1) @Max(50) Integer size) {
}
