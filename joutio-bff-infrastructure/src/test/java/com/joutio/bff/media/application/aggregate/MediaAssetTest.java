package com.joutio.bff.media.application.aggregate;

import com.joutio.bff.media.domain.command.UploadMediaCommand;
import com.joutio.bff.media.domain.model.ImageDimensions;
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
import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MediaAssetTest {

    private static final byte[] CONTENT = {1, 2, 3, 4};

    @Test
    void an_upload_is_stored_under_the_key_of_its_digest_and_served_at_its_url() {
        MediaImage image = MediaImage.of(CONTENT, MediaFormat.PNG, new ImageDimensions(40, 20));
        MediaRightsDeclaration declaration = new MediaRightsDeclaration(AT, "2026-11-15", "Wikimedia");
        UploadMediaCommand command = new UploadMediaCommand(UPLOADER, new MediaFile(CONTENT), declaration);

        MediaAsset asset = MediaAsset.upload(command, image, new MediaPublicBase(PUBLIC_BASE), AT);

        String digestPrefix = image.digest().value().substring(0, 16);
        assertThat(asset.objectKey().value()).isEqualTo("uploads/" + digestPrefix + ".png");
        assertThat(asset.url().value()).isEqualTo(PUBLIC_BASE + "uploads/" + digestPrefix + ".png");
        assertThat(asset.format()).isEqualTo(MediaFormat.PNG);
        assertThat(asset.sizeBytes()).isEqualTo(4);
        assertThat(asset.dimensions()).isEqualTo(new ImageDimensions(40, 20));
        assertThat(asset.digest()).isEqualTo(image.digest());
        assertThat(asset.uploadedBy()).isEqualTo(UPLOADER);
        assertThat(asset.createdAt()).isEqualTo(AT);
        assertThat(asset.rightsDeclaration()).isEqualTo(declaration);
    }

    @Test
    void the_same_content_gets_the_same_key() {
        MediaImage first = MediaImage.of(CONTENT, MediaFormat.JPEG, new ImageDimensions(1, 1));
        MediaImage second = MediaImage.of(CONTENT.clone(), MediaFormat.JPEG, new ImageDimensions(1, 1));

        assertThat(first.objectKey()).isEqualTo(second.objectKey());
    }

    @Test
    void an_upload_needs_a_configured_public_base() {
        assertThatThrownBy(() -> new MediaPublicBase(" "))
                .is(problem(BffError.MEDIA_STORAGE_UNAVAILABLE));
    }
}
