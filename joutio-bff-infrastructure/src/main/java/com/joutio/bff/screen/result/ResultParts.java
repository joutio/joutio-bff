package com.joutio.bff.screen.result;

import com.joutio.bff.screen.shared.DuelPlayerCard;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.progression.domain.query.Activity;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.progression.domain.query.GameReward;
import com.joutio.progression.domain.query.TopicProgress;
import com.joutio.theme.domain.model.TopicTitles;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * Ce que le résultat lit autour de la partie.
 *
 * @param topicTitles les titres saisis par le sujet, pour nommer ceux que le duel débloque
 * @param progress    ce que la progression en sait, {@code null} pour un entraînement (ni Elo, ni XP, ni série)
 */
public record ResultParts(TopicItem topic,
                          TopicTitles topicTitles,
                          Map<String, DuelPlayerCard> players,
                          Language language,
                          @Nullable Progress progress) {

    /**
     * La progression des deux joueurs d'un duel entre humains.
     *
     * @param reward           ce que la partie a rapporté au lecteur, {@code null} tant que rien n'est compté
     * @param opponentReward   ce qu'elle a rapporté à l'adversaire (son Elo après le duel)
     * @param duel             le bilan des duels du lecteur (meilleur Elo, duels classés)
     * @param topicProgress    l'XP du lecteur dans le sujet de la partie
     * @param activity         l'activité du lecteur (sa série)
     * @param opponentActivity l'activité de l'adversaire
     */
    public record Progress(@Nullable GameReward reward,
                           @Nullable GameReward opponentReward,
                           DuelProgress duel,
                           TopicProgress topicProgress,
                           Activity activity,
                           Activity opponentActivity) {
    }
}
