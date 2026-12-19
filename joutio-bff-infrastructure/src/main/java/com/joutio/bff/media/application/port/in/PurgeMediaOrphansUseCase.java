package com.joutio.bff.media.application.port.in;

import com.joutio.bff.media.domain.command.PurgeMediaOrphansCommand;
import com.joutio.bff.media.domain.query.AdminMediaPurge;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Purger les orphelins du stockage, depuis la console. */
@PrimaryPort
public interface PurgeMediaOrphansUseCase {

    /**
     * Supprime les objets déposés sans ligne et les lignes sans objet ; un objet encore référencé est conservé, et la
     * purge est refusée ({@code 503}) si la vérification des références est indisponible.
     */
    CompletableFuture<AdminMediaPurge> purgeOrphans(PurgeMediaOrphansCommand command);
}
