package com.joutio.bff.catalog.application.port.in;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.catalog.domain.model.QueryValue;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Lire la valeur courante d'une ressource du catalogue ({@code GET /api/queries/<requête>/{clé}}). */
@PrimaryPort
public interface ReadQueryUseCase {

    /** La valeur lue chez le service propriétaire, après la règle d'accès de la ressource ; le payload est son JSON brut. */
    CompletableFuture<QueryValue<String>> read(String name, String key, SessionPlayer player);
}
