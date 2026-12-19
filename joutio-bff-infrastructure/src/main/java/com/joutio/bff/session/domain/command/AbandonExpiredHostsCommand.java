package com.joutio.bff.session.domain.command;

import org.jmolecules.architecture.cqrs.Command;

import java.time.Instant;

/** Fermer, sans grâce, les sessions des instances dont le bail est expiré à {@code at}. */
@Command
public record AbandonExpiredHostsCommand(Instant at) {
}
