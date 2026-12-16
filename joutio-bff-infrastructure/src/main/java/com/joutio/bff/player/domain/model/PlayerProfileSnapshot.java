package com.joutio.bff.player.domain.model;

import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.model.PlayerTitle;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Set;

/**
 * L'état d'un profil de joueur, composé de lectures chez leurs propriétaires (sans table) : son Premium (compte
 * identity, {@code null} sans Premium), la récompense Micah et les titres débloqués (progression), les joueurs en
 * relation de blocage avec lui (player).
 */
public record PlayerProfileSnapshot(PlayerIdentifier playerId,
                                    @Nullable PremiumGrant premium,
                                    boolean micahRewarded,
                                    List<PlayerTitle> unlockedTitles,
                                    Set<PlayerIdentifier> blockRelations) implements ValueObject {

    public PlayerProfileSnapshot {
        unlockedTitles = List.copyOf(unlockedTitles);
        blockRelations = Set.copyOf(blockRelations);
    }
}
