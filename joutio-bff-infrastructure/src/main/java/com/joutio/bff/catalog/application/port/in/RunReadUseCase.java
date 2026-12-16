package com.joutio.bff.catalog.application.port.in;

import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.session.domain.model.SessionPlayer;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Lancer une lecture ponctuelle du catalogue ({@code GET /api/queries/<lecture>?…}). */
@PrimaryPort
public interface RunReadUseCase {

    /**
     * La lecture déclarée sous ce nom, que le joueur connecté peut lancer ; inconnue ({@code UNKNOWN_QUERY}) ou réservée aux
     * administrateurs ({@code QUERY_FORBIDDEN}) sinon.
     */
    QueryDeclaration<?> read(String name, SessionPlayer player);

    /** La réponse de la lecture, depuis ses paramètres déjà liés et validés ; {@code null} quand il n'y a rien à rendre. */
    <P> CompletableFuture<Object> run(QueryDeclaration<P> read, SessionPlayer player, P params);
}
