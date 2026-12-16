package com.joutio.bff.media.application.port.in;

import com.joutio.bff.media.domain.command.DeleteMediaObjectCommand;
import com.joutio.bff.media.domain.query.AdminMediaDeleteResult;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Supprimer un objet du bucket et toutes ses lignes, depuis la console. */
@PrimaryPort
public interface DeleteMediaObjectUseCase {

    /**
     * Refuse ({@code 409}) un objet encore référencé par une entité métier, sauf {@code force} ; échoue fermé
     * ({@code 503}) si la vérification des références est indisponible.
     */
    CompletableFuture<AdminMediaDeleteResult> delete(DeleteMediaObjectCommand command);
}
