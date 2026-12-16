package com.joutio.bff.media.application.service;

import com.joutio.bff.media.domain.command.DeleteMediaAssetCommand;
import com.joutio.bff.media.domain.command.DeleteMediaObjectCommand;
import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.MediaAssetSnapshot;
import com.joutio.bff.media.domain.model.MediaObject;
import com.joutio.bff.media.domain.model.MediaObjectCursor;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.domain.model.MediaObjectPage;
import com.joutio.bff.media.domain.model.MediaOrigin;
import com.joutio.bff.media.domain.model.MediaReferences;
import com.joutio.bff.media.domain.port.out.MediaAssetRepositoryPort;
import com.joutio.bff.media.domain.port.out.MediaReferencePort;
import com.joutio.bff.media.domain.port.out.MediaStoragePort;
import com.joutio.bff.media.domain.query.AdminMediaDeleteResult;
import com.joutio.bff.media.domain.query.AdminMediaObjects;
import com.joutio.bff.media.domain.query.AdminMediaOrphans;
import com.joutio.bff.media.domain.query.AdminMediaPurge;
import com.joutio.bff.media.domain.query.AdminMediaStats;
import com.joutio.bff.media.domain.query.AdminMediaUsagePage;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static com.joutio.bff.media.domain.MediaFixtures.PUBLIC_BASE;
import static com.joutio.bff.media.domain.MediaFixtures.UPLOADER;
import static com.joutio.bff.media.domain.MediaFixtures.asset;
import static com.joutio.bff.media.domain.MediaFixtures.object;
import static com.joutio.bff.media.domain.MediaFixtures.properties;
import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class MediaAdminServiceTest {

    private final MediaStoragePort storage = mock(MediaStoragePort.class);
    private final MediaAssetRepositoryPort repository = mock(MediaAssetRepositoryPort.class);
    private final MediaReferencePort references = mock(MediaReferencePort.class);
    private final MediaAdminService service = new MediaAdminService(properties().settings(), storage, repository, references);

    @Test
    void list_enriches_objects_with_assets_and_reference_counts() {
        MediaObject upload = object("uploads/a.jpg", 100);
        when(storage.list(MediaOrigin.UPLOAD, null, 50))
                .thenReturn(new MediaObjectPage(List.of(upload), new MediaObjectCursor("cursor-1")));
        when(repository.findByObjectKeys(List.of(upload.key()))).thenReturn(List.of(asset("uploads/a.jpg")));
        when(references.countReferences(List.of(url("uploads/a.jpg"))))
                .thenReturn(CompletableFuture.completedFuture(new MediaReferences(Map.of(url("uploads/a.jpg"), 2L))));

        AdminMediaObjects page = service.list(MediaOrigin.UPLOAD, null, null, 50).join();

        assertThat(page.nextCursor()).isEqualTo("cursor-1");
        assertThat(page.objects()).singleElement().satisfies(object -> {
            assertThat(object.key()).isEqualTo("uploads/a.jpg");
            assertThat(object.origin()).isEqualTo("UPLOAD");
            assertThat(object.url()).isEqualTo(PUBLIC_BASE + "uploads/a.jpg");
            assertThat(object.assetCount()).isEqualTo(1);
            assertThat(object.uploaders()).containsExactly(UPLOADER.value());
            assertThat(object.referenceCount()).isEqualTo(2L);
        });
    }

    @Test
    void list_filters_by_key_and_clamps_the_size() {
        when(storage.list(null, null, 200))
                .thenReturn(new MediaObjectPage(List.of(object("uploads/cover.jpg", 1), object("uploads/x.jpg", 1)), null));
        when(repository.findByObjectKeys(any())).thenReturn(List.of());
        when(references.countReferences(any())).thenReturn(CompletableFuture.completedFuture(MediaReferences.NONE));

        AdminMediaObjects page = service.list(null, "COVER", null, 1000).join();

        assertThat(page.objects()).extracting(object -> object.key()).containsExactly("uploads/cover.jpg");
        assertThat(page.objects().getFirst().referenceCount()).isZero();
        assertThat(page.nextCursor()).isNull();
    }

    @Test
    void list_tolerates_reference_check_failure() {
        MediaObject upload = object("uploads/a.jpg", 100);
        when(storage.list(null, null, 50)).thenReturn(new MediaObjectPage(List.of(upload), null));
        when(repository.findByObjectKeys(List.of(upload.key()))).thenReturn(List.of());
        when(references.countReferences(List.of(url("uploads/a.jpg"))))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("bus down")));

        AdminMediaObjects page = service.list(null, null, null, 0).join();

        assertThat(page.objects()).singleElement()
                .satisfies(object -> assertThat(object.referenceCount()).isNull());
    }

    @Test
    void delete_object_rejects_referenced_object_without_force() {
        MediaObjectKey key = new MediaObjectKey("uploads/a.jpg");
        when(repository.findByObjectKey(key)).thenReturn(List.of(asset(key.value()), asset(key.value())));
        when(storage.exists(key)).thenReturn(true);
        when(references.countReferences(List.of(url(key.value()))))
                .thenReturn(CompletableFuture.completedFuture(new MediaReferences(Map.of(url(key.value()), 3L))));

        assertThatThrownBy(() -> service.delete(new DeleteMediaObjectCommand(key, false)).join())
                .cause().is(problem(BffError.MEDIA_OBJECT_REFERENCED));
        verify(storage, never()).delete(key);
        verify(repository, never()).deleteByObjectKey(key);
    }

    @Test
    void delete_object_forced_deletes_object_and_all_asset_rows() {
        MediaObjectKey key = new MediaObjectKey("uploads/a.jpg");
        when(repository.findByObjectKey(key)).thenReturn(List.of(asset(key.value()), asset(key.value())));
        when(storage.exists(key)).thenReturn(true);
        when(references.countReferences(List.of(url(key.value()))))
                .thenReturn(CompletableFuture.completedFuture(new MediaReferences(Map.of(url(key.value()), 3L))));

        AdminMediaDeleteResult result = service.delete(new DeleteMediaObjectCommand(key, true)).join();

        assertThat(result.deletedObjects()).isEqualTo(1);
        assertThat(result.deletedAssets()).isEqualTo(2);
        verify(storage).delete(key);
        verify(repository).deleteByObjectKey(key);
    }

    @Test
    void delete_object_unreferenced_deletes_without_force() {
        MediaObjectKey key = new MediaObjectKey("uploads/a.jpg");
        when(repository.findByObjectKey(key)).thenReturn(List.of(asset(key.value())));
        when(storage.exists(key)).thenReturn(true);
        when(references.countReferences(List.of(url(key.value()))))
                .thenReturn(CompletableFuture.completedFuture(MediaReferences.NONE));

        AdminMediaDeleteResult result = service.delete(new DeleteMediaObjectCommand(key, false)).join();

        assertThat(result.deletedObjects()).isEqualTo(1);
        assertThat(result.deletedAssets()).isEqualTo(1);
        verify(storage).delete(key);
        verify(repository).deleteByObjectKey(key);
    }

    @Test
    void delete_object_fails_closed_when_reference_check_unavailable() {
        MediaObjectKey key = new MediaObjectKey("uploads/a.jpg");
        when(repository.findByObjectKey(key)).thenReturn(List.of(asset(key.value())));
        when(storage.exists(key)).thenReturn(true);
        when(references.countReferences(any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("bus down")));

        assertThatThrownBy(() -> service.delete(new DeleteMediaObjectCommand(key, true)).join())
                .cause().is(problem(BffError.MEDIA_REFERENCE_UNAVAILABLE));
        verify(storage, never()).delete(key);
    }

    @Test
    void delete_object_unknown_key_throws_not_found() {
        MediaObjectKey key = new MediaObjectKey("uploads/gone.jpg");
        when(repository.findByObjectKey(key)).thenReturn(List.of());
        when(storage.exists(key)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(new DeleteMediaObjectCommand(key, false)))
                .is(problem(BffError.MEDIA_OBJECT_NOT_FOUND));
        verifyNoInteractions(references);
    }

    @Test
    void delete_asset_removes_the_row() {
        MediaAssetSnapshot asset = asset("uploads/gone.jpg");
        when(repository.findById(asset.id())).thenReturn(Optional.of(asset));

        AdminMediaDeleteResult result = service.delete(new DeleteMediaAssetCommand(asset.id()));

        assertThat(result).isEqualTo(new AdminMediaDeleteResult(0, 1));
        verify(repository).delete(asset.id());
    }

    @Test
    void delete_asset_unknown_id_throws_not_found() {
        MediaAssetIdentifier id = MediaAssetIdentifier.random();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(new DeleteMediaAssetCommand(id)))
                .is(problem(BffError.MEDIA_NOT_FOUND));
    }

    @Test
    void stats_detects_orphan_objects_and_dangling_assets() {
        MediaObject withAsset = object("uploads/a.jpg", 100);
        MediaObject orphan = object("uploads/orphan.jpg", 50);
        MediaObject seed = object("wikipedia/arts/x.jpg", 200);
        when(storage.list(null, null, 1000)).thenReturn(new MediaObjectPage(List.of(withAsset, orphan, seed), null));
        when(repository.findAll()).thenReturn(List.of(asset("uploads/a.jpg"), asset("uploads/gone.jpg")));

        AdminMediaStats stats = service.stats();

        assertThat(stats.assets().count()).isEqualTo(2);
        assertThat(stats.assets().bytes()).isEqualTo(200);
        assertThat(stats.assets().owners()).isEqualTo(1);
        assertThat(stats.orphanObjectCount()).isEqualTo(1);
        assertThat(stats.orphanObjectBytes()).isEqualTo(50);
        assertThat(stats.danglingAssetCount()).isEqualTo(1);
        assertThat(stats.truncated()).isFalse();
        assertThat(stats.buckets()).extracting(AdminMediaStats.BucketStats::origin).containsExactly("SEED", "UPLOAD");
    }

    @Test
    void stats_scans_every_page_of_the_bucket() {
        when(storage.list(null, null, 1000))
                .thenReturn(new MediaObjectPage(List.of(object("uploads/a.jpg", 1)), new MediaObjectCursor("next")));
        when(storage.list(null, new MediaObjectCursor("next"), 1000))
                .thenReturn(new MediaObjectPage(List.of(object("other/b.jpg", 2)), null));
        when(repository.findAll()).thenReturn(List.of());

        AdminMediaStats stats = service.stats();

        assertThat(stats.buckets()).extracting(AdminMediaStats.BucketStats::origin).containsExactly("OTHER", "UPLOAD");
        assertThat(stats.truncated()).isFalse();
    }

    @Test
    void orphans_lists_both_directions() {
        when(storage.list(null, null, 1000))
                .thenReturn(new MediaObjectPage(List.of(object("uploads/orphan.jpg", 50)), null));
        MediaAssetSnapshot dangling = asset("uploads/gone.jpg");
        when(repository.findAll()).thenReturn(List.of(dangling));

        AdminMediaOrphans orphans = service.orphans();

        assertThat(orphans.objects()).singleElement().satisfies(object -> {
            assertThat(object.key()).isEqualTo("uploads/orphan.jpg");
            assertThat(object.assetCount()).isZero();
            assertThat(object.referenceCount()).isNull();
        });
        assertThat(orphans.assets()).singleElement().satisfies(asset -> {
            assertThat(asset.id()).isEqualTo(dangling.id().value());
            assertThat(asset.uploadedBy()).isEqualTo(UPLOADER.value());
        });
    }

    @Test
    void purge_deletes_orphan_objects_and_dangling_assets_but_keeps_referenced() {
        MediaObject referenced = object("uploads/referenced.jpg", 50);
        MediaObject free = object("uploads/free.jpg", 50);
        when(storage.list(null, null, 1000)).thenReturn(new MediaObjectPage(List.of(referenced, free), null));
        MediaAssetSnapshot dangling = asset("uploads/gone.jpg");
        when(repository.findAll()).thenReturn(List.of(dangling));
        when(references.countReferences(List.of(url("uploads/referenced.jpg"), url("uploads/free.jpg"))))
                .thenReturn(CompletableFuture.completedFuture(new MediaReferences(Map.of(
                        url("uploads/referenced.jpg"), 1L,
                        url("uploads/free.jpg"), 0L))));

        AdminMediaPurge result = service.purgeOrphans().join();

        assertThat(result).isEqualTo(new AdminMediaPurge(1, 1, 1));
        verify(storage).delete(free.key());
        verify(storage, never()).delete(referenced.key());
        verify(repository).delete(dangling.id());
    }

    @Test
    void purge_fails_closed_when_reference_check_unavailable() {
        when(storage.list(null, null, 1000))
                .thenReturn(new MediaObjectPage(List.of(object("uploads/orphan.jpg", 50)), null));
        when(repository.findAll()).thenReturn(List.of());
        when(references.countReferences(List.of(url("uploads/orphan.jpg"))))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("bus down")));

        assertThatThrownBy(() -> service.purgeOrphans().join())
                .cause().is(problem(BffError.MEDIA_REFERENCE_UNAVAILABLE));
        verify(storage, never()).delete(any());
    }

    @Test
    void usage_groups_by_player_sorted_by_bytes_with_pagination() {
        MediaAssetSnapshot small = withUploader(asset("uploads/a.jpg"), "user-2");
        when(repository.findAll()).thenReturn(List.of(small, asset("uploads/b.jpg"), asset("uploads/c.jpg")));

        AdminMediaUsagePage usage = service.usage(0, 1);

        assertThat(usage.totalElements()).isEqualTo(2);
        assertThat(usage.totalPages()).isEqualTo(2);
        assertThat(usage.first()).isTrue();
        assertThat(usage.last()).isFalse();
        assertThat(usage.content()).singleElement().satisfies(line -> {
            assertThat(line.uploadedBy()).isEqualTo(UPLOADER.value());
            assertThat(line.assetCount()).isEqualTo(2);
            assertThat(line.bytes()).isEqualTo(200);
        });
    }

    private static MediaUrl url(String objectKey) {
        return new MediaUrl(PUBLIC_BASE + objectKey);
    }

    private static MediaAssetSnapshot withUploader(MediaAssetSnapshot asset, String uploader) {
        return new MediaAssetSnapshot(asset.id(),
                new UserIdentifier(uploader),
                asset.objectKey(),
                asset.url(),
                asset.format(),
                asset.sizeBytes(),
                asset.dimensions(),
                asset.digest(),
                asset.createdAt(),
                asset.rightsDeclaration());
    }
}
