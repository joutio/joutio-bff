package com.joutio.bff.screen.social;

import com.joutio.bff.screen.shared.PlayerRowItem;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;

/**
 * Le Social : les totaux des deux onglets, et la page demandée de l'onglet ouvert, les suivis les plus récents
 * d'abord.
 */
public record SocialScreen(int following, int followers, SocialTab tab, SearchResponse<PlayerRowItem> players) {
}
