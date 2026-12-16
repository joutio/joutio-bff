package com.joutio.bff.media.domain.query;

import com.joutio.bff.media.domain.model.MediaAssetSnapshot;
import com.joutio.bff.media.domain.model.MediaBucketScan;
import com.joutio.bff.media.domain.model.MediaObject;
import com.joutio.bff.media.domain.model.MediaRules;
import org.jmolecules.architecture.cqrs.QueryModel;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Statistiques du stockage média : objets du bucket par origine, catalogue {@code media_asset}, orphelins dans les deux
 * sens (objet sans ligne, ligne sans objet). {@code truncated} : le bucket dépasse la borne du scan (statistiques
 * partielles).
 */
@QueryModel
public record AdminMediaStats(
        List<BucketStats> buckets,
        AssetStats assets,
        long orphanObjectCount,
        long orphanObjectBytes,
        long danglingAssetCount,
        boolean truncated) {

    public static AdminMediaStats of(MediaBucketScan scan, List<MediaAssetSnapshot> assets) {
        List<MediaObject> orphanObjects = MediaRules.orphanObjects(scan.objects(), assets);
        List<MediaAssetSnapshot> danglingAssets = MediaRules.danglingAssets(scan.objects(), assets);
        long orphanObjectBytes = orphanObjects.stream()
                .mapToLong(MediaObject::sizeBytes)
                .sum();
        return new AdminMediaStats(BucketStats.of(scan.objects()),
                AssetStats.of(assets),
                orphanObjects.size(),
                orphanObjectBytes,
                danglingAssets.size(),
                scan.truncated());
    }

    /** Les objets d'une origine du bucket. */
    public record BucketStats(String origin, long count, long bytes) {

        static List<BucketStats> of(List<MediaObject> objects) {
            Map<String, List<MediaObject>> objectsByOrigin = objects.stream()
                    .collect(Collectors.groupingBy(object -> object.key().originLabel()));
            return objectsByOrigin.entrySet().stream()
                    .map(entry -> new BucketStats(entry.getKey(),
                            entry.getValue().size(),
                            entry.getValue().stream().mapToLong(MediaObject::sizeBytes).sum()))
                    .sorted(Comparator.comparing(BucketStats::origin))
                    .toList();
        }
    }

    /** Le catalogue {@code media_asset} : lignes, octets et joueurs distincts. */
    public record AssetStats(long count, long bytes, long owners) {

        static AssetStats of(List<MediaAssetSnapshot> assets) {
            long bytes = assets.stream()
                    .mapToLong(MediaAssetSnapshot::sizeBytes)
                    .sum();
            long owners = assets.stream()
                    .map(MediaAssetSnapshot::uploadedBy)
                    .distinct()
                    .count();
            return new AssetStats(assets.size(), bytes, owners);
        }
    }
}
