package com.joutio.bff.screen.shared;

import com.joutio.progression.domain.model.Badge;
import com.joutio.progression.domain.model.BadgeFamily;
import com.joutio.progression.domain.model.BadgeTier;

/**
 * Un badge en bref, tel que l'écran de déblocage l'affiche : son code, son libellé source, sa famille et son palier, lus
 * dans le catalogue de progression ({@link Badge}). Le client n'en garde aucune copie.
 *
 * @param code   le badge
 * @param label  son libellé source (français) ; le client traduit les exploits connus
 * @param family sa famille
 * @param tier   son palier
 */
public record BadgeItem(Badge code, String label, BadgeFamily family, BadgeTier tier) {

    public static BadgeItem of(Badge badge) {
        return new BadgeItem(badge, badge.label(), badge.family(), badge.tier());
    }
}
