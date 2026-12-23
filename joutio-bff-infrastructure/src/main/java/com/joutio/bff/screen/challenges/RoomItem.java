package com.joutio.bff.screen.challenges;

import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Un salon qui attend ses joueurs, tel que l'écran Défis le montre.
 *
 * @param opponent l'autre joueur, absent d'un salon partagé que personne n'a encore rejoint
 */
public record RoomItem(String roomId, RoomOrigin origin, TopicItem topic, @Nullable PlayerCard opponent,
                       Instant expiresAt) {
}
