package com.joutio.bff.telemetry.domain.model;

/** Sort d'une erreur client remontée : comptée, ou écartée par la limite de débit. */
public enum TelemetryOutcome {
    ACCEPTED,
    RATE_LIMITED
}
