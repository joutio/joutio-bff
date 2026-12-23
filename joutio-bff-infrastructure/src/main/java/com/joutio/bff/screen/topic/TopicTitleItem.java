package com.joutio.bff.screen.topic;

import com.joutio.progression.domain.model.MasteryTier;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Un titre du sujet (onglet Progression), débloqué ou non.
 *
 * @param tier        le palier
 * @param title       le titre personnalisé du sujet pour ce palier, dans la langue du joueur (repli sur le français) ;
 *                    {@code null} : le client compose « palier · sujet »
 * @param xpThreshold l'XP du sujet qui débloque le palier
 * @param unlockedAt  la date de déblocage, {@code null} tant qu'il est verrouillé
 * @param worn        le titre porté par le joueur
 */
public record TopicTitleItem(MasteryTier tier,
                             @Nullable String title,
                             int xpThreshold,
                             @Nullable Instant unlockedAt,
                             boolean worn) {
}
