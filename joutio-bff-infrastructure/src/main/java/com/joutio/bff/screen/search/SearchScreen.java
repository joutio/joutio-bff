package com.joutio.bff.screen.search;

import com.joutio.bff.screen.shared.PlayerRowItem;
import com.joutio.bff.screen.shared.TopicItem;

import java.util.List;

/**
 * La recherche globale : les sujets publiés puis les joueurs trouvés, chacun dans l'ordre de pertinence de son
 * service ; les recherches récentes restent sur l'appareil.
 *
 * @param topics  les sujets les plus suivis dont le texte contient la saisie
 * @param players les joueurs dont le pseudonyme contient la saisie, par ordre alphabétique
 */
public record SearchScreen(List<TopicItem> topics, List<PlayerRowItem> players) {

    /** Résultats par type, au plus. */
    public static final int LIMIT = 12;

    public SearchScreen {
        topics = List.copyOf(topics);
        players = List.copyOf(players);
    }
}
