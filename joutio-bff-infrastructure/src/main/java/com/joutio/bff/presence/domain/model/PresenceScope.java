package com.joutio.bff.presence.domain.model;

import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Une portée de présence : le joueur connecté ({@code roomId} absent), ou le joueur dans un salon. La première session
 * d'une portée y fait entrer le joueur, la dernière l'en fait sortir.
 */
public record PresenceScope(PlayerIdentifier playerId, @Nullable RoomIdentifier roomId) implements ValueObject {

    public PresenceScope {
        Objects.requireNonNull(playerId, "playerId");
    }

    /** Le joueur connecté. */
    public static PresenceScope connection(PlayerIdentifier playerId) {
        return new PresenceScope(playerId, null);
    }

    /** Le joueur dans un salon. */
    public static PresenceScope room(PlayerIdentifier playerId, RoomIdentifier roomId) {
        return new PresenceScope(playerId, Objects.requireNonNull(roomId, "roomId"));
    }

    /** Vrai pour la portée de la connexion, faux pour celle d'un salon. */
    public boolean isConnection() {
        return roomId == null;
    }
}
