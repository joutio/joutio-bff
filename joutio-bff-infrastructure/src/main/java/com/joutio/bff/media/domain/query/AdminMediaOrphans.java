package com.joutio.bff.media.domain.query;

import com.joutio.bff.media.domain.model.MediaAssetSnapshot;
import com.joutio.bff.media.domain.model.MediaBucketScan;
import com.joutio.bff.media.domain.model.MediaPublicBase;
import com.joutio.bff.media.domain.model.MediaRules;
import org.jmolecules.architecture.cqrs.QueryModel;

import java.util.List;

/** Orphelins du stockage : objets déposés sans ligne {@code media_asset} et lignes sans objet. */
@QueryModel
public record AdminMediaOrphans(
        List<AdminMediaObject> objects,
        List<AdminMediaAsset> assets) {

    public static AdminMediaOrphans of(MediaBucketScan scan, List<MediaAssetSnapshot> assets, MediaPublicBase publicBase) {
        List<AdminMediaObject> orphanObjects = MediaRules.orphanObjects(scan.objects(), assets).stream()
                .map(object -> AdminMediaObject.of(object, publicBase, List.of(), null))
                .toList();
        List<AdminMediaAsset> danglingAssets = MediaRules.danglingAssets(scan.objects(), assets).stream()
                .map(AdminMediaAsset::of)
                .toList();
        return new AdminMediaOrphans(orphanObjects, danglingAssets);
    }
}
