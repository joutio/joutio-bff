package com.joutio.bff.media.domain.identifier;

import com.joutio.microservice.core.domain.exception.IdentifierProblems.InvalidIdentifierProblem;
import org.jmolecules.ddd.types.Identifier;

import java.util.UUID;
import org.jspecify.annotations.NonNull;

/** Identifiant d'une image déposée ({@code media_asset}), rendu au joueur avec l'URL de l'image. */
public record MediaAssetIdentifier(UUID value) implements Identifier {

    public MediaAssetIdentifier {
        if (value == null) {
            throw new InvalidIdentifierProblem(MediaAssetIdentifier.class);
        }
    }

    public static MediaAssetIdentifier random() {
        return new MediaAssetIdentifier(UUID.randomUUID());
    }

    @NonNull
    @Override
    public String toString() {
        return value.toString();
    }
}
