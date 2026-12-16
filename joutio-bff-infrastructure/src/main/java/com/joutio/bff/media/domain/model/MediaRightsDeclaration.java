package com.joutio.bff.media.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Déclaration de l'auteur d'un envoi d'image (2026-11-15, cadre LCEN/DSA) : il certifie détenir les droits sur l'image
 * (droit d'auteur, droit à l'image) ou qu'elle est libre de droits, selon la version des CGU en vigueur. Conservée avec
 * l'image comme preuve de son engagement. La version des CGU et la source sont rognées et bornées.
 */
public record MediaRightsDeclaration(Instant declaredAt, @Nullable String termsVersion, @Nullable String sourceNote)
        implements ValueObject {

    public MediaRightsDeclaration {
        if (declaredAt == null) {
            throw BffError.MEDIA_RIGHTS_NOT_DECLARED.problem();
        }
        termsVersion = MediaRules.optionalText(termsVersion, MediaRules.TERMS_VERSION_MAX_LENGTH);
        sourceNote = MediaRules.optionalText(sourceNote, MediaRules.SOURCE_NOTE_MAX_LENGTH);
    }
}
