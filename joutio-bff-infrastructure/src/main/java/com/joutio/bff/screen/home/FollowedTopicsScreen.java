package com.joutio.bff.screen.home;

import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.microservice.core.infrastructure.in.api.request.PageRequest;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.query.TopicCard;
import com.joutio.theme.domain.query.TopicFacetCount;

import java.util.Comparator;
import java.util.List;

/**
 * L'onglet Suivis de l'Accueil : les univers des sujets publiés que le joueur suit, et une page de ces sujets.
 *
 * @param universes les univers représentés, chacun avec son nombre de sujets suivis, dans l'ordre des univers
 * @param total     le nombre de sujets publiés suivis, tous univers confondus
 * @param topics    la page demandée, par ordre alphabétique, restreinte aux univers choisis
 */
public record FollowedTopicsScreen(List<Universe> universes, long total, SearchResponse<TopicItem> topics) {

    /** Un univers et son nombre de sujets suivis. */
    public record Universe(TopicCategory category, long count) {
    }

    public FollowedTopicsScreen {
        universes = List.copyOf(universes);
    }

    /** Le joueur ne suit aucun sujet. */
    public static FollowedTopicsScreen empty(PageRequest page) {
        return new FollowedTopicsScreen(List.of(), 0, ScreenPages.empty(page));
    }

    public static FollowedTopicsScreen of(List<TopicFacetCount> facets, SearchResponse<TopicCard> cards,
                                          Language language) {
        List<Universe> universes = facets.stream()
                .filter(facet -> facet.count() > 0)
                .map(facet -> new Universe(facet.category(), facet.count()))
                .sorted(Comparator.comparing(Universe::category))
                .toList();
        long total = universes.stream().mapToLong(Universe::count).sum();
        return new FollowedTopicsScreen(universes, total, cards.map(card -> TopicItem.of(card, language)));
    }
}
