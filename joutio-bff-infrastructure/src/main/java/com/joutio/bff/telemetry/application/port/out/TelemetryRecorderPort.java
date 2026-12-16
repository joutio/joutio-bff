package com.joutio.bff.telemetry.application.port.out;

import com.joutio.bff.telemetry.domain.model.ClientErrorReport;
import com.joutio.bff.telemetry.domain.model.ProductEventTags;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Les métriques et journaux internes de la télémétrie (Prometheus, Loki), jamais un SaaS. */
@SecondaryPort
public interface TelemetryRecorderPort {

    void productEvent(ProductEventTags tags);

    /** Le diagnostic arrive déjà assaini ({@link ClientErrorReport#sanitized()}). */
    void clientError(ClientErrorReport report);
}
