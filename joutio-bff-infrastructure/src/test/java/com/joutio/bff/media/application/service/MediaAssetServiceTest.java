package com.joutio.bff.media.application.service;

import com.joutio.bff.media.application.aggregate.MediaAsset;
import com.joutio.bff.media.application.port.out.MediaAssets;
import com.joutio.bff.media.application.port.out.MediaReferencePort;
import com.joutio.bff.media.application.port.out.MediaStoragePort;
import com.joutio.bff.media.domain.command.DeleteMediaObjectCommand;
import com.joutio.bff.media.domain.command.MediaAssetCommand.DeleteMediaAssetCommand;
import com.joutio.bff.media.domain.command.MediaAssetCommand.UploadMediaCommand;
import com.joutio.bff.media.domain.command.PurgeMediaOrphansCommand;
import com.joutio.bff.media.domain.command.PurgeUploaderMediaCommand;
import com.joutio.bff.media.domain.event.MediaAssetEvent.MediaAssetDeletedEvent;
import com.joutio.bff.media.domain.event.MediaAssetEvent.MediaUploadedEvent;
import com.joutio.bff.media.domain.event.MediaAssetEvent;
import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.ListMediaObjectsQuery;
import com.joutio.bff.media.domain.model.MediaFile;
import com.joutio.bff.media.domain.model.MediaObject;
import com.joutio.bff.media.domain.model.MediaObjectCursor;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.domain.model.MediaObjectPage;
import com.joutio.bff.media.domain.model.MediaOrigin;
import com.joutio.bff.media.domain.model.MediaReferences;
import com.joutio.bff.media.domain.model.MediaRightsDeclaration;
import com.joutio.bff.media.domain.model.MediaSettings;
import com.joutio.bff.media.domain.model.ReadMediaUsageQuery;
import com.joutio.bff.media.domain.model.ReadUploadedMediaQuery;
import com.joutio.bff.media.domain.query.AdminMediaDeleteResult;
import com.joutio.bff.media.domain.query.AdminMediaObjects;
import com.joutio.bff.media.domain.query.AdminMediaOrphans;
import com.joutio.bff.media.domain.query.AdminMediaPurge;
import com.joutio.bff.media.domain.query.AdminMediaStats;
import com.joutio.bff.media.domain.query.AdminMediaUsagePage;
import com.joutio.bff.media.domain.query.UploadedMedia;
import com.joutio.bff.media.infrastructure.config.MediaProperties;
import com.joutio.bff.media.infrastructure.out.image.ImageIoMediaImageNormalizerAdapter;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.util.unit.DataSize;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;

import static com.joutio.bff.media.domain.MediaFixtures.AT;
import static com.joutio.bff.media.domain.MediaFixtures.PUBLIC_BASE;
import static com.joutio.bff.media.domain.MediaFixtures.UPLOADER;
import static com.joutio.bff.media.domain.MediaFixtures.asset;
import static com.joutio.bff.media.domain.MediaFixtures.object;
import static com.joutio.bff.media.domain.MediaFixtures.properties;
import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * Les images déposées : dépôt (déclaration, normalisation, déduplication, quotas), purge d'un compte, et
 * administration du stockage ; toute suppression passe par l'agrégat, enregistré supprimé puis publié.
 */
class MediaAssetServiceTest {

    private static final MediaRightsDeclaration DECLARATION = new MediaRightsDeclaration(AT, "2026-11-15", null);

    private final MediaStoragePort storage = mock(MediaStoragePort.class);
    private final MediaAssets repository = mock(MediaAssets.class);
    private final MediaReferencePort references = mock(MediaReferencePort.class);
    private final List<MediaAssetEvent> published = new ArrayList<>();
    private final MediaAssetService service = service(true);

    @BeforeEach
    void allowedQuota() {
        when(repository.findByDigestAndUploader(any(), any())).thenReturn(Optional.empty());
        when(repository.findByUploader(UPLOADER)).thenReturn(List.of());
    }

    @Test
    void uploads_the_normalized_image_and_returns_its_public_url() throws IOException {
        UploadedMedia media = uploaded(service.upload(upload(image(400, 200), DECLARATION)));

        ArgumentCaptor<MediaObjectKey> key = ArgumentCaptor.forClass(MediaObjectKey.class);
        verify(storage).put(key.capture(), any());
        assertThat(key.getValue().value()).startsWith("uploads/").endsWith(".jpg");
        assertThat(media.url()).isEqualTo(PUBLIC_BASE + key.getValue().value());
        assertThat(media.contentType()).isEqualTo("image/jpeg");
        assertThat(media.width()).isEqualTo(100);
        assertThat(media.height()).isEqualTo(50);
        ArgumentCaptor<MediaAsset> saved = ArgumentCaptor.forClass(MediaAsset.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().uploadedBy()).isEqualTo(UPLOADER);
        assertThat(saved.getValue().rightsDeclaration()).isEqualTo(DECLARATION);
        assertThat(saved.getValue().createdAt()).isEqualTo(AT);
        assertThat(published).singleElement().isInstanceOf(MediaUploadedEvent.class);
    }

    @Test
    void returns_the_existing_image_for_the_same_content_of_the_same_player() throws IOException {
        MediaAsset existing = asset("uploads/abc.jpg");
        when(repository.findByDigestAndUploader(any(), any())).thenReturn(Optional.of(existing));

        MediaAssetIdentifier media = service.upload(upload(image(20, 20), DECLARATION));

        assertThat(media).isEqualTo(existing.getId());
        verifyNoInteractions(storage);
        verify(repository, never()).save(any());
    }

    @Test
    void requires_the_rights_declaration_when_enforced() throws IOException {
        assertThatThrownBy(() -> service.upload(upload(image(20, 20), null)))
                .is(problem(BffError.MEDIA_RIGHTS_NOT_DECLARED));
        verifyNoInteractions(storage);
    }

    @Test
    void accepts_an_upload_without_declaration_when_not_enforced() throws IOException {
        MediaAssetService lax = service(false);
        UploadedMedia media = uploaded(lax, lax.upload(upload(image(20, 20), null)));

        assertThat(media.url()).startsWith(PUBLIC_BASE);
    }

    @Test
    void rejects_a_file_beyond_the_max_size() {
        byte[] tooBig = new byte[(int) DataSize.ofMegabytes(1).toBytes() + 1];

        assertThatThrownBy(() -> service.upload(upload(tooBig, DECLARATION)))
                .is(problem(BffError.MEDIA_TOO_LARGE));
    }

    @Test
    void rejects_when_the_image_count_quota_is_reached() throws IOException {
        when(repository.findByUploader(UPLOADER)).thenReturn(List.of(asset("uploads/a.jpg"), asset("uploads/b.jpg")));

        assertThatThrownBy(() -> service.upload(upload(image(20, 20), DECLARATION)))
                .is(problem(BffError.MEDIA_QUOTA_EXCEEDED));
        verifyNoInteractions(storage);
    }

    @Test
    void rejects_when_the_byte_quota_is_reached() throws IOException {
        MediaSettings tightSettings = properties(DataSize.ofMegabytes(1),
                100,
                2,
                DataSize.ofBytes(150),
                true).settings();
        MediaAssetService tight = new MediaAssetService(tightSettings,
                new ImageIoMediaImageNormalizerAdapter(properties()),
                storage,
                repository,
                references,
                published::add);
        when(repository.findByUploader(UPLOADER)).thenReturn(List.of(asset("uploads/a.jpg")));

        assertThatThrownBy(() -> tight.upload(upload(image(20, 20), DECLARATION)))
                .is(problem(BffError.MEDIA_QUOTA_EXCEEDED));
    }

    @Test
    void purge_deletes_the_rows_then_the_objects_no_one_else_holds() {
        MediaAsset own = asset("uploads/own.jpg");
        MediaAsset shared = asset("uploads/shared.jpg");
        List<MediaAsset> assets = stored(own, shared);
        when(repository.findByUploader(UPLOADER)).thenReturn(assets);
        when(repository.findByObjectKey(own.objectKey())).thenReturn(List.of());
        when(repository.findByObjectKey(shared.objectKey())).thenReturn(List.of(asset("uploads/shared.jpg")));

        service.purge(new PurgeUploaderMediaCommand(UPLOADER));

        verify(repository, times(2)).save(argThat(MediaAsset::deleted));
        verify(storage).delete(own.objectKey());
        verifyNoMoreInteractions(storage);
    }

    @Test
    void purge_goes_on_when_the_storage_fails() {
        MediaAsset first = asset("uploads/first.jpg");
        MediaAsset second = asset("uploads/second.jpg");
        List<MediaAsset> assets = stored(first, second);
        when(repository.findByUploader(UPLOADER)).thenReturn(assets);
        doThrow(BffError.MEDIA_STORAGE_UNAVAILABLE.problem("stockage")).when(storage).delete(first.objectKey());

        service.purge(new PurgeUploaderMediaCommand(UPLOADER));

        verify(storage).delete(second.objectKey());
    }

    private MediaAssetService service(boolean requireRightsDeclaration) {
        MediaProperties properties = properties(DataSize.ofMegabytes(1),
                100,
                2,
                DataSize.ofKilobytes(10),
                requireRightsDeclaration);
        return new MediaAssetService(properties.settings(),
                new ImageIoMediaImageNormalizerAdapter(properties),
                storage,
                repository,
                references,
                published::add);
    }

    private static UploadMediaCommand upload(byte[] content, MediaRightsDeclaration declaration) {
        return new UploadMediaCommand(MediaAssetIdentifier.random(), UPLOADER, new MediaFile(content), declaration, AT);
    }

    /** L'image enregistrée, relue comme son auteur la reçoit. */
    private UploadedMedia uploaded(MediaAssetIdentifier mediaId) {
        return uploaded(service, mediaId);
    }

    private UploadedMedia uploaded(MediaAssetService uploads, MediaAssetIdentifier mediaId) {
        ArgumentCaptor<MediaAsset> saved = ArgumentCaptor.forClass(MediaAsset.class);
        verify(repository).save(saved.capture());
        when(repository.findById(mediaId)).thenReturn(Optional.of(saved.getValue()));
        return uploads.uploaded(new ReadUploadedMediaQuery(mediaId));
    }

    /** Des images enregistrées, que le dépôt retrouve par leur identifiant. */
    private List<MediaAsset> stored(MediaAsset... assets) {
        for (MediaAsset asset : assets) {
            when(repository.findById(asset.getId())).thenReturn(Optional.of(asset));
        }
        return List.of(assets);
    }

    private static byte[] image(int width, int height) throws IOException {
        BufferedImage buffered = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(buffered, "png", bytes);
        return bytes.toByteArray();
    }

    @Test
    void list_enriches_objects_with_assets_and_reference_counts() {
        MediaObject upload = object("uploads/a.jpg", 100);
        when(storage.list(MediaOrigin.UPLOAD, null, 50))
                .thenReturn(new MediaObjectPage(List.of(upload), new MediaObjectCursor("cursor-1")));
        when(repository.findByObjectKeys(List.of(upload.key()))).thenReturn(List.of(asset("uploads/a.jpg")));
        when(references.countReferences(List.of(url("uploads/a.jpg"))))
                .thenReturn(CompletableFuture.completedFuture(new MediaReferences(Map.of(url("uploads/a.jpg"), 2L))));

        AdminMediaObjects page = service.list(ListMediaObjectsQuery.of(MediaOrigin.UPLOAD, null, null, 50)).join();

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

        AdminMediaObjects page = service.list(ListMediaObjectsQuery.of(null, "COVER", null, 1000)).join();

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

        AdminMediaObjects page = service.list(ListMediaObjectsQuery.of(null, null, null, 0)).join();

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
        verify(repository, never()).save(any());
    }

    @Test
    void delete_object_forced_deletes_object_and_all_asset_rows() {
        MediaObjectKey key = new MediaObjectKey("uploads/a.jpg");
        List<MediaAsset> assets = stored(asset(key.value()), asset(key.value()));
        when(repository.findByObjectKey(key)).thenReturn(assets);
        when(storage.exists(key)).thenReturn(true);
        when(references.countReferences(List.of(url(key.value()))))
                .thenReturn(CompletableFuture.completedFuture(new MediaReferences(Map.of(url(key.value()), 3L))));

        AdminMediaDeleteResult result = service.delete(new DeleteMediaObjectCommand(key, true)).join();

        assertThat(result.deletedObjects()).isEqualTo(1);
        assertThat(result.deletedAssets()).isEqualTo(2);
        verify(storage).delete(key);
        verify(repository, times(2)).save(argThat(MediaAsset::deleted));
    }

    @Test
    void delete_object_unreferenced_deletes_without_force() {
        MediaObjectKey key = new MediaObjectKey("uploads/a.jpg");
        List<MediaAsset> assets = stored(asset(key.value()));
        when(repository.findByObjectKey(key)).thenReturn(assets);
        when(storage.exists(key)).thenReturn(true);
        when(references.countReferences(List.of(url(key.value()))))
                .thenReturn(CompletableFuture.completedFuture(MediaReferences.NONE));

        AdminMediaDeleteResult result = service.delete(new DeleteMediaObjectCommand(key, false)).join();

        assertThat(result.deletedObjects()).isEqualTo(1);
        assertThat(result.deletedAssets()).isEqualTo(1);
        verify(storage).delete(key);
        verify(repository).save(argThat(MediaAsset::deleted));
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
    void delete_asset_removes_the_row_and_publishes_its_deletion() {
        MediaAsset asset = stored(asset("uploads/gone.jpg")).getFirst();

        MediaAssetIdentifier deleted = service.delete(new DeleteMediaAssetCommand(asset.getId()));

        assertThat(deleted).isEqualTo(asset.getId());
        verify(repository).save(argThat(MediaAsset::deleted));
        assertThat(published).containsExactly(new MediaAssetDeletedEvent(asset.getId(), asset.objectKey()));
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
        MediaAsset dangling = asset("uploads/gone.jpg");
        when(repository.findAll()).thenReturn(List.of(dangling));

        AdminMediaOrphans orphans = service.orphans();

        assertThat(orphans.objects()).singleElement().satisfies(object -> {
            assertThat(object.key()).isEqualTo("uploads/orphan.jpg");
            assertThat(object.assetCount()).isZero();
            assertThat(object.referenceCount()).isNull();
        });
        assertThat(orphans.assets()).singleElement().satisfies(asset -> {
            assertThat(asset.id()).isEqualTo(dangling.getId().value());
            assertThat(asset.uploadedBy()).isEqualTo(UPLOADER.value());
        });
    }

    @Test
    void purge_deletes_orphan_objects_and_dangling_assets_but_keeps_referenced() {
        MediaObject referenced = object("uploads/referenced.jpg", 50);
        MediaObject free = object("uploads/free.jpg", 50);
        when(storage.list(null, null, 1000)).thenReturn(new MediaObjectPage(List.of(referenced, free), null));
        MediaAsset dangling = stored(asset("uploads/gone.jpg")).getFirst();
        when(repository.findAll()).thenReturn(List.of(dangling));
        when(references.countReferences(List.of(url("uploads/referenced.jpg"), url("uploads/free.jpg"))))
                .thenReturn(CompletableFuture.completedFuture(new MediaReferences(Map.of(
                        url("uploads/referenced.jpg"), 1L,
                        url("uploads/free.jpg"), 0L))));

        AdminMediaPurge result = service.purgeOrphans(new PurgeMediaOrphansCommand()).join();

        assertThat(result).isEqualTo(new AdminMediaPurge(1, 1, 1));
        verify(storage).delete(free.key());
        verify(storage, never()).delete(referenced.key());
        verify(repository).save(argThat(asset -> asset.deleted() && asset.getId().equals(dangling.getId())));
    }

    @Test
    void purge_fails_closed_when_reference_check_unavailable() {
        when(storage.list(null, null, 1000))
                .thenReturn(new MediaObjectPage(List.of(object("uploads/orphan.jpg", 50)), null));
        when(repository.findAll()).thenReturn(List.of());
        when(references.countReferences(List.of(url("uploads/orphan.jpg"))))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("bus down")));

        assertThatThrownBy(() -> service.purgeOrphans(new PurgeMediaOrphansCommand()).join())
                .cause().is(problem(BffError.MEDIA_REFERENCE_UNAVAILABLE));
        verify(storage, never()).delete(any());
    }

    @Test
    void usage_groups_by_player_sorted_by_bytes_with_pagination() {
        MediaAsset small = withUploader(asset("uploads/a.jpg"), "user-2");
        when(repository.findAll()).thenReturn(List.of(small, asset("uploads/b.jpg"), asset("uploads/c.jpg")));

        AdminMediaUsagePage usage = service.usage(ReadMediaUsageQuery.of(0, 1));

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

    private static MediaAsset withUploader(MediaAsset asset, String uploader) {
        return MediaAsset.restore(asset.getId(),
                0,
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
