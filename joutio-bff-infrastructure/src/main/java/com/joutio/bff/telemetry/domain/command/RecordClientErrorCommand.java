package com.joutio.bff.telemetry.domain.command;

import com.joutio.bff.telemetry.domain.model.ClientErrorReport;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.cqrs.Command;

/** Une erreur remontée par l'app du joueur connecté. */
@Command
public record RecordClientErrorCommand(UserIdentifier player, ClientErrorReport report) {
}
