package com.joutio.bff.account.application.port.in;

import com.joutio.bff.account.domain.command.ConfirmAccountDeletionCommand;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/**
 * Confirmer la suppression du compte : le code vérifié par identity prépare la commande {@code delete-account}, puis
 * le BFF attend que identity ait projeté la suppression.
 */
@PrimaryPort
public interface ConfirmAccountDeletionUseCase {

    /** La commande de suppression ; un code refusé échoue en {@code urn:joutio:bff:account:invalidDeletionCode}. */
    CompletableFuture<UserCommand.DeleteAccountCommand> confirm(ConfirmAccountDeletionCommand command);

    /**
     * Après la commande : une réinscription avec le même e-mail ne doit pas retrouver l'ancien compte encore
     * {@code ACTIVE} ; on attend brièvement le statut {@code DELETED}.
     */
    CompletableFuture<Void> awaitDeleted(UserIdentifier userId);
}
