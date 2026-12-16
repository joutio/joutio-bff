package com.joutio.bff.media.application.support;

import com.joutio.bff.media.application.aggregate.MediaAsset;
import com.joutio.bff.media.domain.model.MediaBucketScan;
import com.joutio.bff.media.domain.model.MediaObject;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.domain.model.MediaPublicBase;
import com.joutio.bff.media.domain.model.MediaRules;
import com.joutio.bff.media.domain.model.UploaderUsage;
import com.joutio.bff.media.domain.query.AdminMediaAsset;
import com.joutio.bff.media.domain.query.AdminMediaObject;
import com.joutio.bff.media.domain.query.AdminMediaOrphans;
import com.joutio.bff.media.domain.query.AdminMediaStats;
import com.joutio.bff.media.domain.query.UploadedMedia;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * L'inventaire des images déposées, rapproché du bucket : orphelins dans les deux sens, usage par joueur, lectures de
 * la console. Fonctions pures sur les agrégats {@link MediaAsset}, que le domaine ne connaît pas.
 */
public final class MediaInventory {

    private MediaInventory() {
    }

    /** Objets déposés ({@code uploads/}) qu'aucune image ne référence. */
    public static List<MediaObject> orphanObjects(List<MediaObject> objects, Collection<MediaAsset> assets) {
        Set<MediaObjectKey> assetKeys = assets.stream()
                .map(MediaAsset::objectKey)
                .collect(Collectors.toSet());
        return MediaRules.orphanObjects(objects, assetKeys);
    }

    /** Images dont l'objet n'existe plus dans le bucket. */
    public static List<MediaAsset> danglingAssets(List<MediaObject> objects, Collection<MediaAsset> assets) {
        Set<MediaObjectKey> bucketKeys = MediaRules.keysOf(objects);
        return assets.stream()
                .filter(asset -> !bucketKeys.contains(asset.objectKey()))
                .toList();
    }

    /** L'usage d'un joueur, compté sur ses images. */
    public static UploaderUsage usageOf(UserIdentifier uploadedBy, Collection<MediaAsset> assets) {
        long totalBytes = assets.stream()
                .mapToLong(MediaAsset::sizeBytes)
                .sum();
        return new UploaderUsage(uploadedBy, assets.size(), totalBytes);
    }

    /** Usage par joueur, trié par octets décroissants puis par joueur. */
    public static List<UploaderUsage> usageByUploader(Collection<MediaAsset> assets) {
        Map<UserIdentifier, List<MediaAsset>> assetsByUploader = assets.stream()
                .collect(Collectors.groupingBy(MediaAsset::uploadedBy));
        List<UploaderUsage> usages = assetsByUploader.entrySet().stream()
                .map(entry -> usageOf(entry.getKey(), entry.getValue()))
                .toList();
        return MediaRules.sortedByBytes(usages);
    }

    /** Statistiques du bucket scanné et du catalogue {@code media_asset}. */
    public static AdminMediaStats stats(MediaBucketScan scan, List<MediaAsset> assets) {
        long bytes = assets.stream()
                .mapToLong(MediaAsset::sizeBytes)
                .sum();
        long owners = assets.stream()
                .map(MediaAsset::uploadedBy)
                .distinct()
                .count();
        AdminMediaStats.AssetStats assetStats = new AdminMediaStats.AssetStats(assets.size(), bytes, owners);
        return AdminMediaStats.of(scan,
                assetStats,
                orphanObjects(scan.objects(), assets),
                danglingAssets(scan.objects(), assets).size());
    }

    /** Orphelins du bucket scanné : objets déposés sans image et images sans objet. */
    public static AdminMediaOrphans orphans(MediaBucketScan scan, List<MediaAsset> assets, MediaPublicBase publicBase) {
        List<AdminMediaObject> orphanObjects = orphanObjects(scan.objects(), assets).stream()
                .map(object -> AdminMediaObject.of(object, publicBase, List.of(), null))
                .toList();
        List<AdminMediaAsset> danglingAssets = danglingAssets(scan.objects(), assets).stream()
                .map(MediaInventory::danglingAsset)
                .toList();
        return new AdminMediaOrphans(orphanObjects, danglingAssets);
    }

    /** Un objet du bucket et les images qui le référencent. */
    public static AdminMediaObject object(MediaObject object,
                                          MediaPublicBase publicBase,
                                          List<MediaAsset> assets,
                                          @Nullable Long referenceCount) {
        List<UserIdentifier> uploaders = assets.stream()
                .map(MediaAsset::uploadedBy)
                .toList();
        return AdminMediaObject.of(object, publicBase, uploaders, referenceCount);
    }

    /** La référence publique d'une image, rendue au joueur qui l'a déposée. */
    public static UploadedMedia uploaded(MediaAsset asset) {
        return UploadedMedia.of(asset.getId(),
                asset.url(),
                asset.format(),
                asset.sizeBytes(),
                asset.dimensions());
    }

    private static AdminMediaAsset danglingAsset(MediaAsset asset) {
        return AdminMediaAsset.of(asset.getId(),
                asset.objectKey(),
                asset.url(),
                asset.uploadedBy(),
                asset.sizeBytes(),
                asset.createdAt());
    }
}
