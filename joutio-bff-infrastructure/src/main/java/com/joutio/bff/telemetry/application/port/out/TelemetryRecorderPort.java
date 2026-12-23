package com.joutio.bff.telemetry.application.port.out;

import com.joutio.bff.telemetry.domain.model.ClientErrorReport;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Les métriques et journaux internes de la télémétrie (Prometheus, Loki), jamais un SaaS. */
@SecondaryPort
public interface TelemetryRecorderPort {

    /** Le diagnostic arrive déjà assaini ({@link ClientErrorReport#sanitized()}). */
    void clientError(ClientErrorReport report);
}
