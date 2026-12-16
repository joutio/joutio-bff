package com.joutio.bff.player.domain.model;

import com.joutio.identity.domain.model.PremiumRules;
import com.joutio.identity.domain.model.PremiumSource;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Le Premium d'un compte : sa source ({@code null} : non accordé) et son échéance ({@code null} : sans échéance). */
public record PremiumGrant(@Nullable PremiumSource source, @Nullable Instant until) implements ValueObject {

    /** Le Premium est actif à cet instant. */
    public boolean activeAt(Instant at) {
        return PremiumRules.isActive(source, until, at);
    }
}
