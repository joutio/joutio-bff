package com.joutio.bff.media.application.service;

import com.joutio.bff.media.domain.command.DeleteMediaAssetCommand;
import com.joutio.bff.media.domain.command.DeleteMediaObjectCommand;
import com.joutio.bff.media.domain.model.MediaAssetSnapshot;
import com.joutio.bff.media.domain.model.MediaBucketScan;
import com.joutio.bff.media.domain.model.MediaObject;
import com.joutio.bff.media.domain.model.MediaObjectCursor;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.domain.model.MediaObjectPage;
import com.joutio.bff.media.domain.model.MediaOrigin;
import com.joutio.bff.media.domain.model.MediaPublicBase;
import com.joutio.bff.media.domain.model.MediaReferences;
import com.joutio.bff.media.domain.model.MediaRules;
import com.joutio.bff.media.domain.model.MediaSettings;
import com.joutio.bff.media.domain.model.UploaderUsage;
import com.joutio.bff.media.domain.port.in.DeleteMediaAssetUseCase;
import com.joutio.bff.media.domain.port.in.DeleteMediaObjectUseCase;
import com.joutio.bff.media.domain.port.in.FindMediaOrphansUseCase;
import com.joutio.bff.media.domain.port.in.ListMediaObjectsUseCase;
import com.joutio.bff.media.domain.port.in.PurgeMediaOrphansUseCase;
import com.joutio.bff.media.domain.port.in.ReadMediaStatisticsUseCase;
import com.joutio.bff.media.domain.port.in.ReadMediaUsageUseCase;
import com.joutio.bff.media.domain.port.out.MediaAssetRepositoryPort;
import com.joutio.bff.media.domain.port.out.MediaReferencePort;
import com.joutio.bff.media.domain.port.out.MediaStoragePort;
import com.joutio.bff.media.domain.query.AdminMediaDeleteResult;
import com.joutio.bff.media.domain.query.AdminMediaObject;
import com.joutio.bff.media.domain.query.AdminMediaObjects;
import com.joutio.bff.media.domain.query.AdminMediaOrphans;
import com.joutio.bff.media.domain.query.AdminMediaPurge;
import com.joutio.bff.media.domain.query.AdminMediaStats;
import com.joutio.bff.media.domain.query.AdminMediaUsage;
import com.joutio.bff.media.domain.query.AdminMediaUsagePage;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.theme.domain.model.MediaUrl;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Administration du stockage média (console d'exploitation) : listing du bucket (dépôts du BFF et images du seed),
 * statistiques, usage par joueur, orphelins entre le bucket et {@code media_asset}, suppression et purge. Toute
 * suppression d'objet vérifie d'abord ses références métier (theme, player) ; si la vérification est indisponible,
 * l'opération échoue fermée ({@code 503}).
 */
@Service
public class MediaAdminService implements ListMediaObjectsUseCase,
        ReadMediaStatisticsUseCase,
        ReadMediaUsageUseCase,
        FindMediaOrphansUseCase,
        DeleteMediaObjectUseCase,
        DeleteMediaAssetUseCase,
        PurgeMediaOrphansUseCase {

    private static final Logger logger = LoggerFactory.getLogger(MediaAdminService.class);

    private final MediaSettings settings;
    private final MediaStoragePort storage;
    private final MediaAssetRepositoryPort repository;
    private final MediaReferencePort references;

    public MediaAdminService(MediaSettings settings,
                             MediaStoragePort storage,
                             MediaAssetRepositoryPort repository,
                             MediaReferencePort references) {
        this.settings = settings;
        this.storage = storage;
        this.repository = repository;
        this.references = references;
    }

    @Override
    public CompletableFuture<AdminMediaObjects> list(@Nullable MediaOrigin origin,
                                                     @Nullable String search,
                                                     @Nullable MediaObjectCursor cursor,
                                                     int size) {
        int pageSize = MediaRules.pageSize(size, MediaRules.DEFAULT_LIST_SIZE, MediaRules.MAX_LIST_SIZE);
        MediaObjectPage page = storage.list(origin, cursor, pageSize);
        List<MediaObject> objects = MediaRules.matching(page.objects(), search);
        if (objects.isEmpty()) {
            return CompletableFuture.completedFuture(AdminMediaObjects.of(List.of(), page.next()));
        }
        MediaPublicBase publicBase = settings.publicBase();
        List<MediaObjectKey> keys = objects.stream()
                .map(MediaObject::key)
                .toList();
        Map<MediaObjectKey, List<MediaAssetSnapshot>> assetsByKey = repository.findByObjectKeys(keys).stream()
                .collect(Collectors.groupingBy(MediaAssetSnapshot::objectKey));
        return references.countReferences(urlsOf(objects, publicBase))
                .handle((counts, error) -> {
                    if (error != null) {
                        logger.warn("Références média indisponibles pour {} objet(s) listé(s)", objects.size(), error);
                    }
                    List<AdminMediaObject> listed = objects.stream()
                            .map(object -> AdminMediaObject.of(object,
                                    publicBase,
                                    assetsByKey.getOrDefault(object.key(), List.of()),
                                    referenceCount(counts, publicBase.urlOf(object.key()))))
                            .toList();
                    return AdminMediaObjects.of(listed, page.next());
                });
    }

    @Override
    public AdminMediaStats stats() {
        return AdminMediaStats.of(scanBucket(), repository.findAll());
    }

    @Override
    public AdminMediaOrphans orphans() {
        return AdminMediaOrphans.of(scanBucket(), repository.findAll(), settings.publicBase());
    }

    @Override
    public AdminMediaUsagePage usage(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = MediaRules.pageSize(size, MediaRules.DEFAULT_USAGE_SIZE, MediaRules.MAX_USAGE_SIZE);
        List<UploaderUsage> usages = MediaRules.usageByUploader(repository.findAll());
        List<AdminMediaUsage> content = usages.stream()
                .skip((long) safePage * safeSize)
                .limit(safeSize)
                .map(AdminMediaUsage::of)
                .toList();
        return AdminMediaUsagePage.of(content, safePage, safeSize, usages.size());
    }

    @Override
    public CompletableFuture<AdminMediaDeleteResult> delete(DeleteMediaObjectCommand command) {
        MediaObjectKey key = command.objectKey();
        List<MediaAssetSnapshot> assets = repository.findByObjectKey(key);
        boolean exists = storage.exists(key);
        if (assets.isEmpty() && !exists) {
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
                    repository.deleteByObjectKey(key);
                    logger.info("Suppression admin média {} : {} objet(s), {} ligne(s) media_asset (force={})",
                            key.value(),
                            deletedObjects,
                            assets.size(),
                            command.force());
                    return new AdminMediaDeleteResult(deletedObjects, assets.size());
                });
    }

    @Override
    public AdminMediaDeleteResult delete(DeleteMediaAssetCommand command) {
        MediaAssetSnapshot asset = repository.findById(command.mediaId())
                .orElseThrow(() -> BffError.MEDIA_NOT_FOUND.problem()
                        .with("mediaId", command.mediaId().value().toString()));
        repository.delete(asset.id());
        logger.info("Suppression admin de la ligne média {} (objet {})",
                asset.id().value(),
                asset.objectKey().value());
        return new AdminMediaDeleteResult(0, 1);
    }

    @Override
    public CompletableFuture<AdminMediaPurge> purgeOrphans() {
        MediaBucketScan scan = scanBucket();
        List<MediaAssetSnapshot> assets = repository.findAll();
        List<MediaObject> orphanObjects = MediaRules.orphanObjects(scan.objects(), assets);
        List<MediaAssetSnapshot> danglingAssets = MediaRules.danglingAssets(scan.objects(), assets);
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
                    danglingAssets.forEach(asset -> repository.delete(asset.id()));
                    logger.info("Purge admin orphelins : {} objet(s), {} ligne(s), {} objet(s) référencé(s) conservé(s)",
                            deletedObjects,
                            danglingAssets.size(),
                            skipped);
                    return new AdminMediaPurge(deletedObjects, danglingAssets.size(), skipped);
                });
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
