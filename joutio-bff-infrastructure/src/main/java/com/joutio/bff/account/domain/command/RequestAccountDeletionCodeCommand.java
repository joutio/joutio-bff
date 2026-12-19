package com.joutio.bff.account.domain.command;

import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.cqrs.Command;

/** Le joueur connecté demande le code par e-mail qui confirmera la suppression de son compte. */
@Command
public record RequestAccountDeletionCodeCommand(UserIdentifier userId) {
}
