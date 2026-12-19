package com.joutio.bff.media.application.port.in;

import com.joutio.bff.media.domain.model.ListMediaObjectsQuery;
import com.joutio.bff.media.domain.query.AdminMediaObjects;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Lister les objets du bucket pour la console, avec leurs lignes {@code media_asset} et leurs références métier. */
@PrimaryPort
public interface ListMediaObjectsUseCase {

    /** Une page d'objets ; sans vérification des références possible, elle est servie avec {@code referenceCount} nul. */
    CompletableFuture<AdminMediaObjects> list(ListMediaObjectsQuery query);
}
