package com.joutio.bff.media.application.aggregate;

import com.joutio.bff.media.domain.command.MediaAssetCommand.DeleteMediaAssetCommand;
import com.joutio.bff.media.domain.command.MediaAssetCommand.UploadMediaCommand;
import com.joutio.bff.media.domain.event.MediaAssetEvent.MediaAssetDeletedEvent;
import com.joutio.bff.media.domain.event.MediaAssetEvent.MediaUploadedEvent;
import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.ImageDimensions;
import com.joutio.bff.media.domain.model.MediaDigest;
import com.joutio.bff.media.domain.model.MediaFile;
import com.joutio.bff.media.domain.model.MediaFormat;
import com.joutio.bff.media.domain.model.MediaImage;
import com.joutio.bff.media.domain.model.MediaPublicBase;
import com.joutio.bff.media.domain.model.MediaRightsDeclaration;
import com.joutio.bff.shared.domain.exception.BffError;
import org.junit.jupiter.api.Test;

import static com.joutio.bff.media.domain.MediaFixtures.AT;
import static com.joutio.bff.media.domain.MediaFixtures.PUBLIC_BASE;
import static com.joutio.bff.media.domain.MediaFixtures.UPLOADER;
import static com.joutio.bff.media.domain.MediaFixtures.asset;
import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Une image déposée par son événement de dépôt, supprimée par son événement de suppression. */
class MediaAssetTest {

    private static final byte[] CONTENT = {1, 2, 3, 4};
    private static final MediaDigest DIGEST = new MediaDigest("9f64a747e1b97f131fabb6b447296c9b6f0201e79fb3c5356e6c77e89b6a806a");

    @Test
    void an_upload_is_stored_under_the_key_of_its_digest_and_served_at_its_url() {
        MediaImage image = new MediaImage(CONTENT, MediaFormat.PNG, new ImageDimensions(40, 20), DIGEST);
        MediaRightsDeclaration declaration = new MediaRightsDeclaration(AT, "2026-11-15", "Wikimedia");
        UploadMediaCommand command = new UploadMediaCommand(MediaAssetIdentifier.random(), UPLOADER,
                new MediaFile(CONTENT), declaration, AT);

        MediaAsset asset = MediaAsset.upload(command, image, new MediaPublicBase(PUBLIC_BASE));

        String digestPrefix = DIGEST.value().substring(0, 16);
        assertThat(asset.getId()).isEqualTo(command.mediaId());
        assertThat(asset.objectKey().value()).isEqualTo("uploads/" + digestPrefix + ".png");
        assertThat(asset.url().value()).isEqualTo(PUBLIC_BASE + "uploads/" + digestPrefix + ".png");
        assertThat(asset.format()).isEqualTo(MediaFormat.PNG);
        assertThat(asset.sizeBytes()).isEqualTo(4);
        assertThat(asset.dimensions()).isEqualTo(new ImageDimensions(40, 20));
        assertThat(asset.digest()).isEqualTo(DIGEST);
        assertThat(asset.uploadedBy()).isEqualTo(UPLOADER);
        assertThat(asset.createdAt()).isEqualTo(AT);
        assertThat(asset.rightsDeclaration()).isEqualTo(declaration);
        assertThat(asset.version()).isEmpty();
        assertThat(asset.pendingEvents()).singleElement().isInstanceOf(MediaUploadedEvent.class);
    }

    @Test
    void the_same_digest_gets_the_same_key() {
        MediaImage first = new MediaImage(CONTENT, MediaFormat.JPEG, new ImageDimensions(1, 1), DIGEST);
        MediaImage second = new MediaImage(CONTENT.clone(), MediaFormat.JPEG, new ImageDimensions(1, 1), DIGEST);

        assertThat(first.objectKey()).isEqualTo(second.objectKey());
    }

    @Test
    void a_deletion_is_applied_once() {
        MediaAsset asset = asset("uploads/a.jpg");

        asset.handle(new DeleteMediaAssetCommand(asset.getId()));
        asset.handle(new DeleteMediaAssetCommand(asset.getId()));

        assertThat(asset.deleted()).isTrue();
        assertThat(asset.pendingEvents()).containsExactly(new MediaAssetDeletedEvent(asset.getId(), asset.objectKey()));
    }

    @Test
    void an_upload_needs_a_configured_public_base() {
        assertThatThrownBy(() -> new MediaPublicBase(" "))
                .is(problem(BffError.MEDIA_STORAGE_UNAVAILABLE));
    }
}
