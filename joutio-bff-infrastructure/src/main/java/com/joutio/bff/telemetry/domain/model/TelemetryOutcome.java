package com.joutio.bff.telemetry.domain.model;

/** Sort d'un événement de télémétrie : compté, refusé (hors liste) ou écarté par la limite de débit. */
public enum TelemetryOutcome {
    ACCEPTED,
    INVALID,
    RATE_LIMITED
}
