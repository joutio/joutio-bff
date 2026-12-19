package com.joutio.bff.media.application.service;

import com.joutio.bff.media.application.aggregate.MediaAsset;
import com.joutio.bff.media.application.port.in.DeleteMediaAssetUseCase;
import com.joutio.bff.media.application.port.in.DeleteMediaObjectUseCase;
import com.joutio.bff.media.application.port.in.FindMediaOrphansUseCase;
import com.joutio.bff.media.application.port.in.ListMediaObjectsUseCase;
import com.joutio.bff.media.application.port.in.PurgeMediaOrphansUseCase;
import com.joutio.bff.media.application.port.in.PurgeUploaderMediaUseCase;
import com.joutio.bff.media.application.port.in.ReadMediaStatisticsUseCase;
import com.joutio.bff.media.application.port.in.ReadMediaUsageUseCase;
import com.joutio.bff.media.application.port.in.ReadUploadedMediaUseCase;
import com.joutio.bff.media.application.port.in.UploadMediaUseCase;
import com.joutio.bff.media.application.port.out.MediaAssets;
import com.joutio.bff.media.application.port.out.MediaEventPort;
import com.joutio.bff.media.application.port.out.MediaImageNormalizerPort;
import com.joutio.bff.media.application.port.out.MediaReferencePort;
import com.joutio.bff.media.application.port.out.MediaStoragePort;
import com.joutio.bff.media.application.support.MediaInventory;
import com.joutio.bff.media.domain.command.DeleteMediaObjectCommand;
import com.joutio.bff.media.domain.command.MediaAssetCommand.DeleteMediaAssetCommand;
import com.joutio.bff.media.domain.command.MediaAssetCommand.UploadMediaCommand;
import com.joutio.bff.media.domain.command.PurgeMediaOrphansCommand;
import com.joutio.bff.media.domain.command.PurgeUploaderMediaCommand;
import com.joutio.bff.media.domain.event.MediaAssetEvent;
import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.ListMediaObjectsQuery;
import com.joutio.bff.media.domain.model.MediaBucketScan;
import com.joutio.bff.media.domain.model.MediaImage;
import com.joutio.bff.media.domain.model.MediaObject;
import com.joutio.bff.media.domain.model.MediaObjectCursor;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.domain.model.MediaObjectPage;
import com.joutio.bff.media.domain.model.MediaPublicBase;
import com.joutio.bff.media.domain.model.MediaReferences;
import com.joutio.bff.media.domain.model.MediaRules;
import com.joutio.bff.media.domain.model.MediaSettings;
import com.joutio.bff.media.domain.model.ReadMediaUsageQuery;
import com.joutio.bff.media.domain.model.ReadUploadedMediaQuery;
import com.joutio.bff.media.domain.model.UploaderUsage;
import com.joutio.bff.media.domain.query.AdminMediaDeleteResult;
import com.joutio.bff.media.domain.query.AdminMediaObject;
import com.joutio.bff.media.domain.query.AdminMediaObjects;
import com.joutio.bff.media.domain.query.AdminMediaOrphans;
import com.joutio.bff.media.domain.query.AdminMediaPurge;
import com.joutio.bff.media.domain.query.AdminMediaStats;
import com.joutio.bff.media.domain.query.AdminMediaUsage;
import com.joutio.bff.media.domain.query.AdminMediaUsagePage;
import com.joutio.bff.media.domain.query.UploadedMedia;
import com.joutio.bff.shared.application.support.AggregateCommandLoop;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.theme.domain.model.MediaUrl;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Les images déposées : dépôt par un joueur (déclaration de droits, normalisation, déduplication, quota), purge à la
 * suppression du compte, et administration du stockage (console d'exploitation) : listing du bucket (dépôts du BFF et
 * images du seed), statistiques, usage par joueur, orphelins entre le bucket et {@code media_asset}, suppression et
 * purge. Toute suppression d'objet vérifie d'abord ses références métier (theme, player) ; si la vérification est
 * indisponible, l'opération échoue fermée ({@code 503}).
 */
@Service
public class MediaAssetService implements UploadMediaUseCase,
        ReadUploadedMediaUseCase,
        PurgeUploaderMediaUseCase,
        ListMediaObjectsUseCase,
        ReadMediaStatisticsUseCase,
        ReadMediaUsageUseCase,
        FindMediaOrphansUseCase,
        DeleteMediaObjectUseCase,
        DeleteMediaAssetUseCase,
        PurgeMediaOrphansUseCase {

    private static final Logger logger = LoggerFactory.getLogger(MediaAssetService.class);

    private final MediaSettings settings;
    private final MediaImageNormalizerPort normalizer;
    private final MediaStoragePort storage;
    private final MediaAssets assets;
    private final MediaReferencePort references;
    private final AggregateCommandLoop<MediaAsset, MediaAssetIdentifier, MediaAssetEvent> loop;

    public MediaAssetService(MediaSettings settings,
                             MediaImageNormalizerPort normalizer,
                             MediaStoragePort storage,
                             MediaAssets assets,
                             MediaReferencePort references,
                             MediaEventPort events) {
        this.settings = settings;
        this.normalizer = normalizer;
        this.storage = storage;
        this.assets = assets;
        this.references = references;
        this.loop = new AggregateCommandLoop<>(this::require, assets::save, MediaAsset::pendingEvents,
                events::publish);
    }

    @Override
    public MediaAssetIdentifier upload(UploadMediaCommand command) {
        settings.admit(command.rightsDeclaration(), command.file());
        MediaImage image = normalizer.normalize(command.file());
        Optional<MediaAsset> existing = assets.findByDigestAndUploader(image.digest(), command.uploadedBy());
        if (existing.isPresent()) {
            return existing.get().getId();
        }
        UploaderUsage usage = MediaInventory.usageOf(command.uploadedBy(), assets.findByUploader(command.uploadedBy()));
        settings.quota().admit(usage, image.sizeBytes());
        MediaAsset asset = MediaAsset.upload(command, image, settings.publicBase());
        storage.put(asset.objectKey(), image);
        loop.create(asset);
        logger.info("Image déposée par {} : {} ({} octets, {}x{})",
                command.uploadedBy().value(),
                asset.objectKey().value(),
                asset.sizeBytes(),
                asset.dimensions().width(),
                asset.dimensions().height());
        return asset.getId();
    }

    @Override
    public UploadedMedia uploaded(ReadUploadedMediaQuery query) {
        return MediaInventory.uploaded(require(query.mediaId()));
    }

    /** Un objet partagé avec un autre compte reste dans le bucket ; un échec du stockage laisse un orphelin. */
    @Override
    public void purge(PurgeUploaderMediaCommand command) {
        List<MediaAsset> owned = assets.findByUploader(command.uploadedBy());
        owned.forEach(asset -> deleteAsset(asset.getId()));
        owned.stream()
                .map(MediaAsset::objectKey)
                .distinct()
                .filter(objectKey -> assets.findByObjectKey(objectKey).isEmpty())
                .forEach(this::deleteObjectQuietly);
    }

    @Override
    public CompletableFuture<AdminMediaObjects> list(ListMediaObjectsQuery query) {
        MediaObjectPage page = storage.list(query.origin(), query.cursor(), query.size());
        List<MediaObject> objects = MediaRules.matching(page.objects(), query.search());
        if (objects.isEmpty()) {
            return CompletableFuture.completedFuture(AdminMediaObjects.of(List.of(), page.next()));
        }
        MediaPublicBase publicBase = settings.publicBase();
        List<MediaObjectKey> keys = objects.stream()
                .map(MediaObject::key)
                .toList();
        Map<MediaObjectKey, List<MediaAsset>> assetsByKey = assets.findByObjectKeys(keys).stream()
                .collect(Collectors.groupingBy(MediaAsset::objectKey));
        return references.countReferences(urlsOf(objects, publicBase))
                .handle((counts, error) -> {
                    if (error != null) {
                        logger.warn("Références média indisponibles pour {} objet(s) listé(s)", objects.size(), error);
                    }
                    List<AdminMediaObject> listed = objects.stream()
                            .map(object -> MediaInventory.object(object,
                                    publicBase,
                                    assetsByKey.getOrDefault(object.key(), List.of()),
                                    referenceCount(counts, publicBase.urlOf(object.key()))))
                            .toList();
                    return AdminMediaObjects.of(listed, page.next());
                });
    }

    @Override
    public AdminMediaStats stats() {
        return MediaInventory.stats(scanBucket(), assets.findAll());
    }

    @Override
    public AdminMediaOrphans orphans() {
        return MediaInventory.orphans(scanBucket(), assets.findAll(), settings.publicBase());
    }

    @Override
    public AdminMediaUsagePage usage(ReadMediaUsageQuery query) {
        List<UploaderUsage> usages = MediaInventory.usageByUploader(assets.findAll());
        List<AdminMediaUsage> content = usages.stream()
                .skip((long) query.page() * query.size())
                .limit(query.size())
                .map(AdminMediaUsage::of)
                .toList();
        return AdminMediaUsagePage.of(content, query.page(), query.size(), usages.size());
    }

    @Override
    public CompletableFuture<AdminMediaDeleteResult> delete(DeleteMediaObjectCommand command) {
        MediaObjectKey key = command.objectKey();
        List<MediaAsset> keyAssets = assets.findByObjectKey(key);
        boolean exists = storage.exists(key);
        if (keyAssets.isEmpty() && !exists) {
            throw BffError.MEDIA_OBJECT_NOT_FOUND.problem().with("objectKey", key.value());
        }
        MediaUrl url = settings.publicBase().urlOf(key);
        return references.countReferences(List.of(url))
                .handle((counts, error) -> {
                    if (error != null) {
                        logger.error("Vérification des références média indisponible pour {}", key.value(), error);
                        throw BffError.MEDIA_REFERENCE_UNAVAILABLE.problem(
                                "vérification des références impossible pour " + key.value());
                    }
                    return counts;
                })
                .thenApply(counts -> {
                    counts.admitDeletion(key, url, command.force());
                    int deletedObjects = 0;
                    if (exists) {
                        storage.delete(key);
                        deletedObjects = 1;
                    }
                    keyAssets.forEach(asset -> deleteAsset(asset.getId()));
                    logger.info("Suppression admin média {} : {} objet(s), {} ligne(s) media_asset (force={})",
                            key.value(),
                            deletedObjects,
                            keyAssets.size(),
                            command.force());
                    return new AdminMediaDeleteResult(deletedObjects, keyAssets.size());
                });
    }

    @Override
    public MediaAssetIdentifier delete(DeleteMediaAssetCommand command) {
        MediaAssetIdentifier mediaId = loop.execute(command.mediaId(), asset -> asset.handle(command));
        logger.info("Suppression admin de la ligne média {}", mediaId);
        return mediaId;
    }

    @Override
    public CompletableFuture<AdminMediaPurge> purgeOrphans(PurgeMediaOrphansCommand command) {
        MediaBucketScan scan = scanBucket();
        List<MediaAsset> catalog = assets.findAll();
        List<MediaObject> orphanObjects = MediaInventory.orphanObjects(scan.objects(), catalog);
        List<MediaAsset> danglingAssets = MediaInventory.danglingAssets(scan.objects(), catalog);
        MediaPublicBase publicBase = settings.publicBase();
        return references.countReferences(urlsOf(orphanObjects, publicBase))
                .handle((counts, error) -> {
                    if (error != null) {
                        logger.error("Purge d'orphelins refusée : vérification des références indisponible", error);
                        throw BffError.MEDIA_REFERENCE_UNAVAILABLE.problem(
                                "vérification des références impossible, purge refusée");
                    }
                    int deletedObjects = 0;
                    int skipped = 0;
                    for (MediaObject object : orphanObjects) {
                        if (counts.of(publicBase.urlOf(object.key())) > 0) {
                            skipped++;
                        } else {
                            storage.delete(object.key());
                            deletedObjects++;
                        }
                    }
                    danglingAssets.forEach(asset -> deleteAsset(asset.getId()));
                    logger.info("Purge admin orphelins : {} objet(s), {} ligne(s), {} objet(s) référencé(s) conservé(s)",
                            deletedObjects,
                            danglingAssets.size(),
                            skipped);
                    return new AdminMediaPurge(deletedObjects, danglingAssets.size(), skipped);
                });
    }

    private MediaAsset require(MediaAssetIdentifier mediaId) {
        return assets.findById(mediaId)
                .orElseThrow(() -> BffError.MEDIA_NOT_FOUND.problem().with("mediaId", mediaId.toString()));
    }

    private void deleteAsset(MediaAssetIdentifier mediaId) {
        loop.execute(mediaId, asset -> asset.handle(new DeleteMediaAssetCommand(mediaId)));
    }

    private void deleteObjectQuietly(MediaObjectKey objectKey) {
        try {
            storage.delete(objectKey);
        } catch (RuntimeException e) {
            logger.warn("Objet média orphelin non supprimé : {}", objectKey.value(), e);
        }
    }

    /** Lit le bucket page par page, jusqu'à la borne du scan. */
    private MediaBucketScan scanBucket() {
        List<MediaObject> objects = new ArrayList<>();
        MediaObjectCursor cursor = null;
        int pages = 0;
        do {
            MediaObjectPage page = storage.list(null, cursor, MediaRules.SCAN_PAGE_SIZE);
            objects.addAll(page.objects());
            cursor = page.next();
            pages++;
        } while (cursor != null && pages < MediaRules.MAX_SCAN_PAGES);
        return new MediaBucketScan(objects, cursor != null);
    }

    private static List<MediaUrl> urlsOf(List<MediaObject> objects, MediaPublicBase publicBase) {
        return objects.stream()
                .map(object -> publicBase.urlOf(object.key()))
                .toList();
    }

    private static @Nullable Long referenceCount(@Nullable MediaReferences counts, MediaUrl url) {
        if (counts == null) {
            return null;
        }
        return counts.of(url);
    }
}
