package com.joutio.bff.screen.challenges;

import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.bff.screen.shared.TopicItem;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Un défi en attente, tel que l'écran Défis le montre. Les décomptes (« expire dans », « relancer dans ») restent au
 * client, à partir de ces instants et de l'horloge serveur.
 *
 * @param opponent     l'autre joueur : l'auteur d'un défi reçu, l'adversaire d'un défi envoyé
 * @param rematch      le défi a été lancé depuis le résultat d'une partie
 * @param remindableAt d'un défi envoyé : quand une relance est permise ; absent d'un défi reçu
 */
public record ChallengeItem(String challengeId,
                            PlayerCard opponent,
                            TopicItem topic,
                            boolean rematch,
                            Instant issuedAt,
                            Instant expiresAt,
                            @Nullable Instant remindableAt) {
}
