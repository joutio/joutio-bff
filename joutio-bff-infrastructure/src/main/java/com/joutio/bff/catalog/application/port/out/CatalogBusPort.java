package com.joutio.bff.catalog.application.port.out;

import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import com.joutio.bff.session.domain.model.SessionPlayer;
import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.CompletableFuture;

/** Le bus Axon du catalogue : la mécanique générique qui lit une ressource, lance une lecture et envoie une commande. */
@SecondaryPort
public interface CatalogBusPort {

    /**
     * Le JSON du record de la ressource tel que le service propriétaire l'a sérialisé, {@code null} s'il n'existe pas ;
     * une réponse en erreur échoue le futur.
     */
    <R> CompletableFuture<@Nullable String> valueJson(SubscribableQueryDeclaration<R> query, String key);

    /** Une lecture ponctuelle, au nom de ce joueur. */
    <P> CompletableFuture<Object> run(QueryDeclaration<P> read, SessionPlayer player, P params);

    /**
     * Une commande de contrat, envoyée au service propriétaire ; rend sa réponse (l'id créé, ou rien). Le nom de la
     * commande du catalogue qualifie ses refus.
     */
    CompletableFuture<Object> send(String name, Object command);
}
