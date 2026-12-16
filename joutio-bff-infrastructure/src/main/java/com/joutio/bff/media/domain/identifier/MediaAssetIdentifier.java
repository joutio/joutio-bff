package com.joutio.bff.media.domain.identifier;

import org.jmolecules.ddd.types.Identifier;

import java.util.Objects;
import java.util.UUID;

/** Identifiant d'une image déposée ({@code media_asset}), rendu au joueur avec l'URL de l'image. */
public record MediaAssetIdentifier(UUID value) implements Identifier {

    public MediaAssetIdentifier {
        Objects.requireNonNull(value, "value");
    }

    public static MediaAssetIdentifier random() {
        return new MediaAssetIdentifier(UUID.randomUUID());
    }
}
