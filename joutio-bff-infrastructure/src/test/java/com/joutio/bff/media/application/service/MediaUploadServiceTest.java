package com.joutio.bff.media.application.service;

import com.joutio.bff.media.domain.command.PurgeUploaderMediaCommand;
import com.joutio.bff.media.domain.command.UploadMediaCommand;
import com.joutio.bff.media.domain.model.MediaAssetSnapshot;
import com.joutio.bff.media.domain.model.MediaFile;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.domain.model.MediaRightsDeclaration;
import com.joutio.bff.media.domain.model.MediaSettings;
import com.joutio.bff.media.domain.port.out.MediaAssetRepositoryPort;
import com.joutio.bff.media.domain.port.out.MediaStoragePort;
import com.joutio.bff.media.domain.query.UploadedMedia;
import com.joutio.bff.media.infrastructure.config.MediaProperties;
import com.joutio.bff.media.infrastructure.out.image.ImageIoMediaImageNormalizerAdapter;
import com.joutio.bff.shared.domain.exception.BffError;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.util.unit.DataSize;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import javax.imageio.ImageIO;

import static com.joutio.bff.media.domain.MediaFixtures.AT;
import static com.joutio.bff.media.domain.MediaFixtures.PUBLIC_BASE;
import static com.joutio.bff.media.domain.MediaFixtures.UPLOADER;
import static com.joutio.bff.media.domain.MediaFixtures.asset;
import static com.joutio.bff.media.domain.MediaFixtures.properties;
import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class MediaUploadServiceTest {

    private static final MediaRightsDeclaration DECLARATION = new MediaRightsDeclaration(AT, "2026-11-15", null);

    private final MediaStoragePort storage = mock(MediaStoragePort.class);
    private final MediaAssetRepositoryPort repository = mock(MediaAssetRepositoryPort.class);
    private final MediaUploadService service = service(true);

    @BeforeEach
    void allowedQuota() {
        when(repository.findByDigestAndUploader(any(), any())).thenReturn(Optional.empty());
        when(repository.findByUploader(UPLOADER)).thenReturn(List.of());
    }

    @Test
    void uploads_the_normalized_image_and_returns_its_public_url() throws IOException {
        UploadedMedia media = service.upload(upload(image(400, 200), DECLARATION));

        ArgumentCaptor<MediaObjectKey> key = ArgumentCaptor.forClass(MediaObjectKey.class);
        verify(storage).put(key.capture(), any());
        assertThat(key.getValue().value()).startsWith("uploads/").endsWith(".jpg");
        assertThat(media.url()).isEqualTo(PUBLIC_BASE + key.getValue().value());
        assertThat(media.contentType()).isEqualTo("image/jpeg");
        assertThat(media.width()).isEqualTo(100);
        assertThat(media.height()).isEqualTo(50);
        ArgumentCaptor<MediaAssetSnapshot> saved = ArgumentCaptor.forClass(MediaAssetSnapshot.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().uploadedBy()).isEqualTo(UPLOADER);
        assertThat(saved.getValue().rightsDeclaration()).isEqualTo(DECLARATION);
        assertThat(saved.getValue().createdAt()).isEqualTo(AT);
    }

    @Test
    void returns_the_existing_image_for_the_same_content_of_the_same_player() throws IOException {
        MediaAssetSnapshot existing = asset("uploads/abc.jpg");
        when(repository.findByDigestAndUploader(any(), any())).thenReturn(Optional.of(existing));

        UploadedMedia media = service.upload(upload(image(20, 20), DECLARATION));

        assertThat(media.id()).isEqualTo(existing.id().value());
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
        UploadedMedia media = service(false).upload(upload(image(20, 20), null));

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
        MediaUploadService tight = new MediaUploadService(tightSettings,
                new ImageIoMediaImageNormalizerAdapter(properties()),
                storage,
                repository,
                Clock.fixed(AT, ZoneOffset.UTC));
        when(repository.findByUploader(UPLOADER)).thenReturn(List.of(asset("uploads/a.jpg")));

        assertThatThrownBy(() -> tight.upload(upload(image(20, 20), DECLARATION)))
                .is(problem(BffError.MEDIA_QUOTA_EXCEEDED));
    }

    @Test
    void purge_deletes_the_rows_then_the_objects_no_one_else_holds() {
        MediaObjectKey own = new MediaObjectKey("uploads/own.jpg");
        when(repository.deleteByUploader(UPLOADER)).thenReturn(List.of(own));

        service.purge(new PurgeUploaderMediaCommand(UPLOADER));

        verify(storage).delete(own);
        verifyNoMoreInteractions(storage);
    }

    @Test
    void purge_goes_on_when_the_storage_fails() {
        MediaObjectKey first = new MediaObjectKey("uploads/first.jpg");
        MediaObjectKey second = new MediaObjectKey("uploads/second.jpg");
        when(repository.deleteByUploader(UPLOADER)).thenReturn(List.of(first, second));
        doThrow(BffError.MEDIA_STORAGE_UNAVAILABLE.problem("stockage")).when(storage).delete(first);

        service.purge(new PurgeUploaderMediaCommand(UPLOADER));

        verify(storage).delete(second);
    }

    private MediaUploadService service(boolean requireRightsDeclaration) {
        MediaProperties properties = properties(DataSize.ofMegabytes(1),
                100,
                2,
                DataSize.ofKilobytes(10),
                requireRightsDeclaration);
        return new MediaUploadService(properties.settings(),
                new ImageIoMediaImageNormalizerAdapter(properties),
                storage,
                repository,
                Clock.fixed(AT, ZoneOffset.UTC));
    }

    private static UploadMediaCommand upload(byte[] content, MediaRightsDeclaration declaration) {
        return new UploadMediaCommand(UPLOADER, new MediaFile(content), declaration);
    }

    private static byte[] image(int width, int height) throws IOException {
        BufferedImage buffered = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(buffered, "png", bytes);
        return bytes.toByteArray();
    }
}
