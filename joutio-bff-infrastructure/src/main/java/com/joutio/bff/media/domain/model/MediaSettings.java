package com.joutio.bff.media.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * Réglages du dépôt d'images : base publique des objets, taille maximale d'un fichier envoyé (avant normalisation),
 * quota par joueur et déclaration de droits exigée (LCEN/DSA).
 */
public record MediaSettings(String publicBaseUrl,
                            long maxFileSizeBytes,
                            MediaQuota quota,
                            boolean requireRightsDeclaration) implements ValueObject {

    /** La base publique des objets ; non configurée, le stockage est indisponible ({@code 503}). */
    public MediaPublicBase publicBase() {
        return new MediaPublicBase(publicBaseUrl);
    }

    /**
     * Admet un envoi avant normalisation : la déclaration de droits est exigée si les réglages l'imposent
     * ({@code 400}), et le fichier ne dépasse pas la taille maximale ({@code 413}).
     */
    public void admit(@Nullable MediaRightsDeclaration rightsDeclaration, MediaFile file) {
        if (rightsDeclaration == null && requireRightsDeclaration) {
            throw BffError.MEDIA_RIGHTS_NOT_DECLARED.problem();
        }
        long fileSize = file.sizeBytes();
        if (fileSize > maxFileSizeBytes) {
            throw BffError.MEDIA_TOO_LARGE.problem(
                    "fichier de " + fileSize + " octets (max " + maxFileSizeBytes + " octets)");
        }
    }
}
