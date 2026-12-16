package com.joutio.bff.telemetry.application.port.in;

import com.joutio.bff.telemetry.domain.command.RecordProductEventCommand;
import com.joutio.bff.telemetry.domain.model.TelemetryOutcome;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Compter un événement produit de l'allowlist, dans la limite de débit du joueur. */
@PrimaryPort
public interface RecordProductEventUseCase {

    TelemetryOutcome recordProductEvent(RecordProductEventCommand command);
}
