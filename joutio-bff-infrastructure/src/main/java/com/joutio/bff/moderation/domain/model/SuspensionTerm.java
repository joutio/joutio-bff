package com.joutio.bff.moderation.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;

/**
 * La durée d'une suspension de compte : définitive, sans durée, ou temporaire, d'une durée strictement positive de
 * 3650 jours au plus ; une durée incohérente est refusée ({@code 400}).
 */
public record SuspensionTerm(boolean permanent, @Nullable Integer durationHours) implements ValueObject {

    /** 3650 jours. */
    public static final int MAX_SUSPENSION_HOURS = 3650 * 24;

    public SuspensionTerm {
        if (permanent && durationHours != null) {
            throw BffError.INVALID_SUSPENSION_REQUEST.problem("Une suspension définitive ne doit pas porter de durée");
        }
        if (!permanent && (durationHours == null || durationHours <= 0)) {
            throw BffError.INVALID_SUSPENSION_REQUEST.problem(
                    "Une suspension temporaire doit porter une durée strictement positive");
        }
        if (!permanent && durationHours > MAX_SUSPENSION_HOURS) {
            throw BffError.INVALID_SUSPENSION_REQUEST.problem("La durée maximale d'une suspension est de 3650 jours");
        }
    }

    /** L'échéance de la suspension commencée à {@code now}, aucune pour une suspension définitive. */
    public @Nullable Instant endFrom(Instant now) {
        if (permanent) {
            return null;
        }
        return now.plus(Duration.ofHours(durationHours));
    }
}
