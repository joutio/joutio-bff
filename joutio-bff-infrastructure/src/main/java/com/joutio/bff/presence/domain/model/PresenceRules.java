package com.joutio.bff.presence.domain.model;

import java.time.Duration;

/** Cadences de la présence partagée par les pods. */
public final class PresenceRules {

    /** Cadence de renouvellement des sessions d'un pod. */
    public static final Duration RENEW_INTERVAL = Duration.ofSeconds(30);
    /** Une session non renouvelée depuis ce délai appartient à un pod mort. */
    public static final Duration SESSION_TTL = Duration.ofSeconds(90);

    private PresenceRules() {
    }
}
