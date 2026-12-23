package com.joutio.bff.account.application.port.in;

import com.joutio.bff.account.domain.command.ConfirmAccountDeletionCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/**
 * Supprimer le compte avec le code reçu par e-mail : identity vérifie le code, supprime le compte, puis le BFF rend la
 * main une fois la suppression projetée (une réinscription avec le même e-mail ne retrouve pas l'ancien compte).
 */
@PrimaryPort
public interface DeleteAccountUseCase {

    /** Un code refusé échoue en {@code urn:joutio:bff:account:invalidDeletionCode}. */
    CompletableFuture<Void> delete(ConfirmAccountDeletionCommand command);
}
