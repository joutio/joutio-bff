package com.joutio.bff.account.domain.command;

import com.joutio.bff.account.domain.model.AccountDeletionCode;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.cqrs.Command;

/** Le joueur confirme la suppression de son compte avec le code reçu par e-mail ({@code POST /api/me/deletion}). */
@Command
public record ConfirmAccountDeletionCommand(UserIdentifier userId, AccountDeletionCode code) {
}
