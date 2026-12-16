package com.joutio.bff.media.application.port.in;

import com.joutio.bff.media.domain.model.MediaObjectCursor;
import com.joutio.bff.media.domain.model.MediaOrigin;
import com.joutio.bff.media.domain.query.AdminMediaObjects;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.CompletableFuture;

/** Lister les objets du bucket pour la console, avec leurs lignes {@code media_asset} et leurs références métier. */
@PrimaryPort
public interface ListMediaObjectsUseCase {

    /**
     * Une page d'objets d'une origine ({@code null} : toutes) dont la clé contient {@code search} ({@code null} : tous).
     * Sans vérification des références possible, la page est servie avec {@code referenceCount} nul.
     */
    CompletableFuture<AdminMediaObjects> list(@Nullable MediaOrigin origin,
                                              @Nullable String search,
                                              @Nullable MediaObjectCursor cursor,
                                              int size);
}
