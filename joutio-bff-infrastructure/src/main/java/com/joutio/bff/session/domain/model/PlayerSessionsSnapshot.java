package com.joutio.bff.session.domain.model;

import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.List;
import java.util.Objects;

/** L'état des sessions d'un joueur : toutes ses sessions ouvertes, sur tous les pods. */
public record PlayerSessionsSnapshot(PlayerIdentifier playerId, List<PlayerSession> sessions) implements ValueObject {

    public PlayerSessionsSnapshot {
        Objects.requireNonNull(playerId, "playerId");
        sessions = List.copyOf(sessions);
    }
}
