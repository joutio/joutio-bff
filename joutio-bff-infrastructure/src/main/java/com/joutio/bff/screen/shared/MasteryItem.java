package com.joutio.bff.screen.shared;

import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.progression.domain.model.Xp;
import org.jspecify.annotations.Nullable;

/**
 * La maîtrise d'un joueur dans un sujet, telle qu'un écran la montre.
 *
 * @param xp              XP cumulée dans le sujet
 * @param tier            palier atteint
 * @param nextTier        palier suivant, {@code null} au dernier
 * @param progressPercent progression vers le palier suivant (0 à 100)
 * @param remainingXp     XP qui reste avant le palier suivant
 */
public record MasteryItem(int xp, MasteryTier tier, @Nullable MasteryTier nextTier, int progressPercent,
                          int remainingXp) {

    public static MasteryItem of(Xp topicXp) {
        MasteryTier tier = MasteryTier.tierFor(topicXp);
        return new MasteryItem(topicXp.value(), tier, tier.next(), tier.progressPercent(topicXp),
                tier.remainingXp(topicXp).value());
    }
}
