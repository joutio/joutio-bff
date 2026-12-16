package com.joutio.bff.shared.infrastructure.in.api.response;

import java.time.Instant;

/**
 * Horloge serveur utilisée pour synchroniser les chronos de l'arène.
 */
public record ServerTime(
        Instant serverTime,
        long epochMillis
) {
}
