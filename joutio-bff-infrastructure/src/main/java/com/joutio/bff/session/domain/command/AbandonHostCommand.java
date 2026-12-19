package com.joutio.bff.session.domain.command;

import com.joutio.bff.session.domain.identifier.HostIdentifier;
import org.jmolecules.architecture.cqrs.Command;

import java.time.Instant;

/**
 * Fermer toutes les sessions portées par une instance, sans grâce : celles d'une incarnation précédente de l'instance
 * qui démarre, ou les siennes à son arrêt.
 */
@Command
public record AbandonHostCommand(HostIdentifier host, Instant at) {
}
