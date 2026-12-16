package com.joutio.bff.telemetry.application.port.in;

import com.joutio.bff.telemetry.domain.command.RecordClientErrorCommand;
import com.joutio.bff.telemetry.domain.model.TelemetryOutcome;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Compter et journaliser une erreur du navigateur, dans la limite de débit du joueur. */
@PrimaryPort
public interface RecordClientErrorUseCase {

    TelemetryOutcome recordClientError(RecordClientErrorCommand command);
}
