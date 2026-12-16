package com.joutio.bff.room.domain.model;

import org.jmolecules.ddd.types.ValueObject;

/**
 * Limites de création de duels, miroir de {@code DUEL_LIMITS} dans {@code @joutio/client} (premium) : défis en attente
 * et salons entre joueurs selon le plan, salons bot identiques pour tous. 0 = illimité.
 */
public record DuelLimits(int pendingChallenges,
                         int openRooms,
                         int premiumPendingChallenges,
                         int premiumOpenRooms,
                         int botRooms) implements ValueObject {

    /** Plafond de défis PENDING créés par un joueur du plan ({@link Integer#MAX_VALUE} = illimité). */
    public int maxPendingChallenges(boolean premium) {
        if (premium) {
            return limit(premiumPendingChallenges);
        }
        return limit(pendingChallenges);
    }

    /** Plafond de salons WAITING_PLAYERS entre joueurs créés par un joueur du plan ({@link Integer#MAX_VALUE} = illimité). */
    public int maxOpenRooms(boolean premium) {
        if (premium) {
            return limit(premiumOpenRooms);
        }
        return limit(openRooms);
    }

    /** Plafond de salons bot ouverts, identique pour tous ({@link Integer#MAX_VALUE} = illimité). */
    public int maxBotRooms() {
        return limit(botRooms);
    }

    private static int limit(int configured) {
        if (configured <= 0) {
            return Integer.MAX_VALUE;
        }
        return configured;
    }
}
