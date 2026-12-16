package com.joutio.bff.media.application.port.out;

import com.joutio.bff.media.domain.model.MediaReferences;
import com.joutio.theme.domain.model.MediaUrl;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Références des images dans les autres services (theme : sujets et questions ; player : bannières de profil). */
@SecondaryPort
public interface MediaReferencePort {

    /** Les références de chaque URL ; toute indisponibilité remonte en échec du futur. */
    CompletableFuture<MediaReferences> countReferences(List<MediaUrl> urls);
}
