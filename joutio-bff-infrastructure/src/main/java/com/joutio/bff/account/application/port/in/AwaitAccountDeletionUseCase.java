package com.joutio.bff.account.application.port.in;

import com.joutio.bff.account.domain.model.AwaitAccountDeletionQuery;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/**
 * Attendre la suppression confirmée d'un compte : une réinscription avec le même e-mail ne doit pas retrouver l'ancien
 * compte encore {@code ACTIVE} ; on attend brièvement le statut {@code DELETED}.
 */
@PrimaryPort
public interface AwaitAccountDeletionUseCase {

    /** Terminé au statut {@code DELETED}, ou après l'attente bornée. */
    CompletableFuture<Void> awaitDeleted(AwaitAccountDeletionQuery query);
}
