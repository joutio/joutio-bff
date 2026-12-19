package com.joutio.bff.session.domain.command;

import com.joutio.bff.session.domain.identifier.HostIdentifier;
import org.jmolecules.architecture.cqrs.Command;

import java.time.Instant;

/** Renouveler le bail d'une instance : elle porte encore ses sessions. */
@Command
public record RenewHostLeaseCommand(HostIdentifier host, Instant at) {
}
