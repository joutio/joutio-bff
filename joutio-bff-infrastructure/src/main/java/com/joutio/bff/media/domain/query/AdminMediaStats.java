package com.joutio.bff.media.domain.query;

import com.joutio.bff.media.domain.model.MediaBucketScan;
import com.joutio.bff.media.domain.model.MediaObject;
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

    /** Les statistiques du bucket scanné, avec celles du catalogue et les orphelins déjà rapprochés. */
    public static AdminMediaStats of(MediaBucketScan scan,
                                     AssetStats assets,
                                     List<MediaObject> orphanObjects,
                                     long danglingAssetCount) {
        long orphanObjectBytes = orphanObjects.stream()
                .mapToLong(MediaObject::sizeBytes)
                .sum();
        return new AdminMediaStats(BucketStats.of(scan.objects()),
                assets,
                orphanObjects.size(),
                orphanObjectBytes,
                danglingAssetCount,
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
    }
}
