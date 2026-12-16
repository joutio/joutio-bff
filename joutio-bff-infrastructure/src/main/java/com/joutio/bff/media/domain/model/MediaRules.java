package com.joutio.bff.media.domain.model;

import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Règles du stockage des médias : bornes des listes d'administration et calculs d'inventaire. */
public final class MediaRules {

    /** Taille de page par défaut et maximale du listing des objets. */
    public static final int DEFAULT_LIST_SIZE = 50;
    public static final int MAX_LIST_SIZE = 200;
    /** Taille de page par défaut et maximale de l'usage par joueur. */
    public static final int DEFAULT_USAGE_SIZE = 50;
    public static final int MAX_USAGE_SIZE = 200;
    /** Scan complet du bucket (statistiques, orphelins) : pages de 1000 clés, 50 pages au plus. */
    public static final int SCAN_PAGE_SIZE = 1000;
    public static final int MAX_SCAN_PAGES = 50;
    /** Longueurs maximales de la déclaration de droits. */
    public static final int TERMS_VERSION_MAX_LENGTH = 32;
    public static final int SOURCE_NOTE_MAX_LENGTH = 255;
    /** Caractères de l'empreinte repris dans la clé d'un objet déposé. */
    public static final int OBJECT_KEY_DIGEST_LENGTH = 16;
    /** Libellé de l'origine d'un objet qui n'est ni un dépôt ni une image du seed. */
    public static final String OTHER_ORIGIN = "OTHER";

    private MediaRules() {
    }

    /** Taille de page demandée, ramenée au défaut si elle est nulle ou négative, et bornée. */
    public static int pageSize(int requested, int defaultSize, int maxSize) {
        if (requested <= 0) {
            return defaultSize;
        }
        return Math.min(requested, maxSize);
    }

    /** Texte facultatif : rogné, {@code null} s'il est vide, coupé à {@code maxLength}. */
    public static @Nullable String optionalText(@Nullable String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() <= maxLength) {
            return trimmed;
        }
        return trimmed.substring(0, maxLength);
    }

    /** Objets dont la clé contient la recherche, sans tenir compte de la casse ({@code null} : tous). */
    public static List<MediaObject> matching(List<MediaObject> objects, @Nullable String search) {
        if (search == null || search.isBlank()) {
            return objects;
        }
        String needle = search.toLowerCase(Locale.ROOT);
        return objects.stream()
                .filter(object -> object.key().value().toLowerCase(Locale.ROOT).contains(needle))
                .toList();
    }

    /** Objets déposés ({@code uploads/}) qu'aucune ligne ne référence. */
    public static List<MediaObject> orphanObjects(List<MediaObject> objects, Collection<MediaAssetSnapshot> assets) {
        Set<MediaObjectKey> assetKeys = assets.stream()
                .map(MediaAssetSnapshot::objectKey)
                .collect(Collectors.toSet());
        return objects.stream()
                .filter(object -> object.key().origin().filter(MediaOrigin.UPLOAD::equals).isPresent())
                .filter(object -> !assetKeys.contains(object.key()))
                .toList();
    }

    /** Lignes dont l'objet n'existe plus dans le bucket. */
    public static List<MediaAssetSnapshot> danglingAssets(List<MediaObject> objects,
                                                           Collection<MediaAssetSnapshot> assets) {
        Set<MediaObjectKey> bucketKeys = objects.stream()
                .map(MediaObject::key)
                .collect(Collectors.toSet());
        return assets.stream()
                .filter(asset -> !bucketKeys.contains(asset.objectKey()))
                .toList();
    }

    /** Usage par joueur, trié par octets décroissants puis par joueur. */
    public static List<UploaderUsage> usageByUploader(Collection<MediaAssetSnapshot> assets) {
        Map<UserIdentifier, List<MediaAssetSnapshot>> assetsByUploader = assets.stream()
                .collect(Collectors.groupingBy(MediaAssetSnapshot::uploadedBy));
        Comparator<UploaderUsage> byBytesDescending = Comparator.comparingLong(UploaderUsage::totalBytes).reversed();
        Comparator<UploaderUsage> thenByUploader = byBytesDescending
                .thenComparing(usage -> usage.uploadedBy().value());
        return assetsByUploader.entrySet().stream()
                .map(entry -> UploaderUsage.of(entry.getKey(), entry.getValue()))
                .sorted(thenByUploader)
                .toList();
    }
}
