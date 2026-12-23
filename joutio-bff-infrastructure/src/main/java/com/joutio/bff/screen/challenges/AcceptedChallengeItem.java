package com.joutio.bff.screen.challenges;

import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.matchmaking.domain.model.ChallengeStatus;
import org.jspecify.annotations.Nullable;

/**
 * Un défi accepté, tel que l'écran Défis le montre jusqu'à sa purge : son salon se prépare ({@code ACCEPTED}), s'est
 * ouvert ({@code ROOM_OPENED}, le salon est aussi dans les salons de défi) ou n'a pas pu s'ouvrir ({@code FAILED}).
 * Celui qui accepte suit ainsi son acceptation jusqu'au salon.
 *
 * @param opponent l'autre joueur
 * @param sent     le joueur a lancé ce défi ; sinon il l'a accepté
 * @param roomId   le salon des deux joueurs, une fois ouvert
 */
public record AcceptedChallengeItem(String challengeId,
                                    PlayerCard opponent,
                                    TopicItem topic,
                                    boolean rematch,
                                    boolean sent,
                                    ChallengeStatus status,
                                    @Nullable String roomId) {
}
