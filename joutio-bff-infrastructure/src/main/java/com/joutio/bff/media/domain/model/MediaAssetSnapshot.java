package com.joutio.bff.media.domain.model;

import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * État complet d'une image déposée, tel que le stockage l'enregistre : auteur, clé et URL de l'objet, format, taille,
 * dimensions, empreinte, date de dépôt et déclaration de droits ({@code null} pour les dépôts antérieurs au
 * 2026-11-15 ou faits sans déclaration).
 */
public record MediaAssetSnapshot(
        MediaAssetIdentifier id,
        UserIdentifier uploadedBy,
        MediaObjectKey objectKey,
        MediaUrl url,
        MediaFormat format,
        long sizeBytes,
        ImageDimensions dimensions,
        MediaDigest digest,
        Instant createdAt,
        @Nullable MediaRightsDeclaration rightsDeclaration) implements ValueObject {
}
