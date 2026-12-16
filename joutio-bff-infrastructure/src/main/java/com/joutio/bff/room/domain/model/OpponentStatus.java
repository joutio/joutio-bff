package com.joutio.bff.room.domain.model;

import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.AccountStatusRules;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * L'adversaire d'un défi : statut de son compte (identity, {@code null} s'il est inconnu ou illisible) et existence de
 * son profil (player).
 */
public record OpponentStatus(PlayerIdentifier opponentId,
                             @Nullable AccountStatus accountStatus,
                             @Nullable Instant suspendedUntil,
                             boolean profileFound) implements ValueObject {

    /** Le compte est supprimé. */
    public boolean deleted() {
        return accountStatus == AccountStatus.DELETED;
    }

    /** Le compte est suspendu à cet instant. */
    public boolean suspendedAt(Instant at) {
        if (accountStatus == null) {
            return false;
        }
        return AccountStatusRules.isSuspended(accountStatus, suspendedUntil, at);
    }
}
