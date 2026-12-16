package com.joutio.bff.room.domain.model;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Set;

/**
 * L'état d'un duelliste, composé de lectures chez leurs propriétaires (sans table) : son Premium (identity), les
 * limites de duels du BFF, ses salles non terminales (matchmaking), les joueurs en relation de blocage avec lui
 * (player), son Elo ({@code null} sans progression) et sa langue.
 */
public record DuelistSnapshot(PlayerIdentifier playerId,
                              boolean premium,
                              DuelLimits limits,
                              List<OpenRoom> openRooms,
                              Set<PlayerIdentifier> blockRelations,
                              @Nullable Rating rating,
                              Language language) implements ValueObject {

    public DuelistSnapshot {
        openRooms = List.copyOf(openRooms);
        blockRelations = Set.copyOf(blockRelations);
    }
}
