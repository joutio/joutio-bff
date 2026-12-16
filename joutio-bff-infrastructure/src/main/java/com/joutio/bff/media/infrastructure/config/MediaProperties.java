package com.joutio.bff.media.infrastructure.config;

import com.joutio.bff.media.domain.model.MediaQuota;
import com.joutio.bff.media.domain.model.MediaSettings;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

/**
 * Configuration média ({@code joutio.media.*}) : stockage objet S3/MinIO, URL publique des objets, bornes d'envoi et de
 * normalisation, quotas et déclaration de droits. En prod, l'endpoint et le bucket viennent du ConfigMap
 * ({@code joutio-bff-config}) et les clés du SealedSecret {@code joutio-bff-media}.
 */
@ConfigurationProperties(prefix = "joutio.media")
public record MediaProperties(
        /** Base publique des objets (Ingress {@code media.}) : l'URL stockée est la base suivie de la clé d'objet. */
        @DefaultValue("") String publicBaseUrl,
        S3 s3,
        /** Taille maximale du fichier envoyé (avant normalisation). */
        @DefaultValue("5MB") DataSize maxFileSize,
        /** Dimension maximale de sortie (jamais d'agrandissement). */
        @DefaultValue("1600") int maxDimension,
        /** Dimension maximale acceptée en entrée (garde contre la décompression abusive). */
        @DefaultValue("8000") int maxInputDimension,
        /** Nombre de pixels maximal accepté en entrée. */
        @DefaultValue("40000000") long maxPixels,
        /** Qualité JPEG de sortie (0..1). */
        @DefaultValue("0.85") double jpegQuality,
        /** Quota : nombre d'images stockées par joueur. */
        @DefaultValue("200") long maxAssetsPerUser,
        /** Quota : octets normalisés stockés par joueur. */
        @DefaultValue("100MB") DataSize maxBytesPerUser,
        /** Déclaration de droits exigée (LCEN/DSA) ; désactivable le temps que les anciennes apps se mettent à jour. */
        @DefaultValue("true") boolean requireRightsDeclaration) {

    public MediaProperties {
        if (s3 == null) {
            s3 = new S3(null, null, null, null, null, true);
        }
    }

    /** Les réglages de dépôt et de stockage, value object du domaine. */
    public MediaSettings settings() {
        MediaQuota quota = new MediaQuota(maxAssetsPerUser, maxBytesPerUser.toBytes());
        return new MediaSettings(
                publicBaseUrl,
                maxFileSize.toBytes(),
                quota,
                requireRightsDeclaration);
    }

    public record S3(
            String endpoint,
            String region,
            String bucket,
            String accessKey,
            String secretKey,
            /** MinIO : adressage par chemin ({@code path-style}) obligatoire hors DNS wildcard. */
            @DefaultValue("true") boolean pathStyle) {
    }
}
