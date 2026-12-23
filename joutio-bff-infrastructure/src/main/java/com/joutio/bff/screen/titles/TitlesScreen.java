package com.joutio.bff.screen.titles;

import com.joutio.bff.screen.shared.EquippedTitleItem;
import com.joutio.bff.screen.shared.TitleItem;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.jspecify.annotations.Nullable;

/**
 * Tous les titres du joueur, à plat : le titre qu'il porte, et la page demandée de ses titres débloqués.
 *
 * @param equipped le titre porté, {@code null} sans titre
 */
public record TitlesScreen(@Nullable EquippedTitleItem equipped, SearchResponse<TitleItem> titles) {
}
