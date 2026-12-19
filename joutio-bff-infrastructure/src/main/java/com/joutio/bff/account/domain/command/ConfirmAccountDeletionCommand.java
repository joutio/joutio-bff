package com.joutio.bff.account.domain.command;

import com.joutio.bff.account.domain.model.AccountDeletionCode;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.cqrs.Command;

import java.time.Instant;

/** Le joueur confirme la suppression de son compte avec le code reçu par e-mail ({@code delete-account}). */
@Command
public record ConfirmAccountDeletionCommand(UserIdentifier userId, AccountDeletionCode code, Instant at) {
}
