package com.joutio.bff.player.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Set;

/** Les joueurs en relation de blocage avec un joueur, dans un sens ou dans l'autre (lus chez player). */
public record BlockRelations(Set<PlayerIdentifier> players) implements ValueObject {

    public BlockRelations {
        players = Set.copyOf(players);
    }

    /**
     * Refuse une action envers un joueur en relation de blocage : refus générique ({@code player:unavailable}), sans
     * dire qui a bloqué qui.
     */
    public void requireNotBlockedWith(PlayerIdentifier otherId) {
        if (players.contains(otherId)) {
            throw BffError.PLAYER_UNAVAILABLE.problem().with("userId", otherId.value());
        }
    }
}
