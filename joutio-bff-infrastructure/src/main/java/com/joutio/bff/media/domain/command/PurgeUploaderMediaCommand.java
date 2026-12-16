package com.joutio.bff.media.domain.command;

import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.cqrs.Command;

/** Effacement des images personnelles d'un compte supprimé (les objets partagés avec d'autres comptes restent). */
@Command
public record PurgeUploaderMediaCommand(UserIdentifier uploadedBy) {
}
