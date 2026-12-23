package com.joutio.bff.screen.settings;

import com.joutio.bff.screen.shared.PlayerRowItem;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;

/** Les joueurs que le joueur connecté bloque, les plus récents d'abord. */
public record BlockedPlayersScreen(SearchResponse<PlayerRowItem> players) {
}
