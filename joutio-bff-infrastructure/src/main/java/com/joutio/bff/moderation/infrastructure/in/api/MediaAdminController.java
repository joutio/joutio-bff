package com.joutio.bff.moderation.infrastructure.in.api;

import com.joutio.bff.media.application.port.in.DeleteMediaAssetUseCase;
import com.joutio.bff.media.application.port.in.DeleteMediaObjectUseCase;
import com.joutio.bff.media.application.port.in.FindMediaOrphansUseCase;
import com.joutio.bff.media.application.port.in.ListMediaObjectsUseCase;
import com.joutio.bff.media.application.port.in.PurgeMediaOrphansUseCase;
import com.joutio.bff.media.application.port.in.ReadMediaStatisticsUseCase;
import com.joutio.bff.media.application.port.in.ReadMediaUsageUseCase;
import com.joutio.bff.media.domain.command.DeleteMediaObjectCommand;
import com.joutio.bff.media.domain.command.MediaAssetCommand.DeleteMediaAssetCommand;
import com.joutio.bff.media.domain.command.PurgeMediaOrphansCommand;
import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.ListMediaObjectsQuery;
import com.joutio.bff.media.domain.model.MediaObjectCursor;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.domain.model.MediaOrigin;
import com.joutio.bff.media.domain.model.ReadMediaUsageQuery;
import com.joutio.bff.media.domain.query.AdminMediaDeleteResult;
import com.joutio.bff.media.domain.query.AdminMediaObjects;
import com.joutio.bff.media.domain.query.AdminMediaOrphans;
import com.joutio.bff.media.domain.query.AdminMediaPurge;
import com.joutio.bff.media.domain.query.AdminMediaStats;
import com.joutio.bff.media.domain.query.AdminMediaUsagePage;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/admin/media} : console d'administration du stockage média (bucket MinIO {@code joutio-media}) : listing
 * des objets (dépôts du BFF et images du seed), statistiques, usage par joueur, orphelins entre le bucket et
 * {@code media_asset}, suppression et purge. Réservée au rôle {@code ROLE_ADMIN} (claim {@code roles} du jeton
 * identity) ; supprimer un objet référencé exige {@code force=true}.
 */
@RestController
@RequestMapping("/api/admin/media")
@PreAuthorize("hasRole('ADMIN')")
@PrimaryAdapter
public class MediaAdminController {

    private final ListMediaObjectsUseCase listMediaObjects;
    private final ReadMediaStatisticsUseCase readMediaStatistics;
    private final FindMediaOrphansUseCase findMediaOrphans;
    private final ReadMediaUsageUseCase readMediaUsage;
    private final DeleteMediaObjectUseCase deleteMediaObject;
    private final DeleteMediaAssetUseCase deleteMediaAsset;
    private final PurgeMediaOrphansUseCase purgeMediaOrphans;

    public MediaAdminController(ListMediaObjectsUseCase listMediaObjects,
                                ReadMediaStatisticsUseCase readMediaStatistics,
                                FindMediaOrphansUseCase findMediaOrphans,
                                ReadMediaUsageUseCase readMediaUsage,
                                DeleteMediaObjectUseCase deleteMediaObject,
                                DeleteMediaAssetUseCase deleteMediaAsset,
                                PurgeMediaOrphansUseCase purgeMediaOrphans) {
        this.listMediaObjects = listMediaObjects;
        this.readMediaStatistics = readMediaStatistics;
        this.findMediaOrphans = findMediaOrphans;
        this.readMediaUsage = readMediaUsage;
        this.deleteMediaObject = deleteMediaObject;
        this.deleteMediaAsset = deleteMediaAsset;
        this.purgeMediaOrphans = purgeMediaOrphans;
    }

    @GetMapping("/objects")
    public CompletableFuture<ResponseEntity<AdminMediaObjects>> objects(
            @RequestParam(required = false) @Nullable MediaOrigin origin,
            @RequestParam(required = false) @Nullable String q,
            @RequestParam(required = false) @Nullable String cursor,
            @RequestParam(defaultValue = "50") int size) {
        return listMediaObjects.list(ListMediaObjectsQuery.of(origin, q, MediaObjectCursor.ofNullable(cursor), size))
                .thenApply(ResponseEntity::ok);
    }

    @GetMapping("/stats")
    public ResponseEntity<AdminMediaStats> stats() {
        return ResponseEntity.ok(readMediaStatistics.stats());
    }

    @GetMapping("/orphans")
    public ResponseEntity<AdminMediaOrphans> orphans() {
        return ResponseEntity.ok(findMediaOrphans.orphans());
    }

    @GetMapping("/usage")
    public ResponseEntity<AdminMediaUsagePage> usage(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return ResponseEntity.ok(readMediaUsage.usage(ReadMediaUsageQuery.of(page, size)));
    }

    @DeleteMapping("/objects")
    public CompletableFuture<ResponseEntity<AdminMediaDeleteResult>> deleteObject(
            @RequestParam String key,
            @RequestParam(defaultValue = "false") boolean force) {
        DeleteMediaObjectCommand command = new DeleteMediaObjectCommand(new MediaObjectKey(key), force);
        return deleteMediaObject.delete(command).thenApply(ResponseEntity::ok);
    }

    @DeleteMapping("/assets/{mediaId}")
    public ResponseEntity<AdminMediaDeleteResult> deleteAsset(@PathVariable UUID mediaId) {
        DeleteMediaAssetCommand command = new DeleteMediaAssetCommand(new MediaAssetIdentifier(mediaId));
        deleteMediaAsset.delete(command);
        return ResponseEntity.ok(AdminMediaDeleteResult.oneAsset());
    }

    @PostMapping("/purge-orphans")
    public CompletableFuture<ResponseEntity<AdminMediaPurge>> purgeOrphans() {
        return purgeMediaOrphans.purgeOrphans(new PurgeMediaOrphansCommand()).thenApply(ResponseEntity::ok);
    }
}
