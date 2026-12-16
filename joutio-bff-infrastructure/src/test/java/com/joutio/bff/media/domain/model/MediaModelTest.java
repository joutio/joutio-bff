package com.joutio.bff.media.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static com.joutio.bff.media.domain.MediaFixtures.UPLOADER;
import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MediaModelTest {

    @Test
    void a_file_is_never_empty() {
        assertThatThrownBy(() -> new MediaFile(new byte[0])).is(problem(BffError.MEDIA_FILE_MISSING));
    }

    @Test
    void an_object_key_is_required() {
        assertThatThrownBy(() -> new MediaObjectKey("  ")).is(problem(BffError.INVALID_MEDIA_ADMIN_REQUEST));
    }

    @Test
    void an_object_key_tells_its_origin() {
        assertThat(new MediaObjectKey("uploads/a.jpg").originLabel()).isEqualTo("UPLOAD");
        assertThat(new MediaObjectKey("wikipedia/a.jpg").originLabel()).isEqualTo("SEED");
        assertThat(new MediaObjectKey("misc/a.jpg").originLabel()).isEqualTo("OTHER");
    }

    @Test
    void a_rights_declaration_trims_and_bounds_its_texts() {
        MediaRightsDeclaration declaration = new MediaRightsDeclaration(Instant.EPOCH,
                "  " + "v".repeat(40) + " ",
                " ");

        assertThat(declaration.termsVersion()).hasSize(MediaRules.TERMS_VERSION_MAX_LENGTH);
        assertThat(declaration.sourceNote()).isNull();
    }

    @Test
    void the_quota_refuses_one_image_too_many() {
        MediaQuota quota = new MediaQuota(2, 1000);

        quota.admit(new UploaderUsage(UPLOADER, 1, 900), 100);
        assertThatThrownBy(() -> quota.admit(new UploaderUsage(UPLOADER, 2, 0), 1))
                .is(problem(BffError.MEDIA_QUOTA_EXCEEDED));
        assertThatThrownBy(() -> quota.admit(new UploaderUsage(UPLOADER, 1, 900), 101))
                .is(problem(BffError.MEDIA_QUOTA_EXCEEDED));
    }

    @Test
    void a_page_size_falls_back_to_the_default_and_is_bounded() {
        assertThat(MediaRules.pageSize(0, 50, 200)).isEqualTo(50);
        assertThat(MediaRules.pageSize(500, 50, 200)).isEqualTo(200);
        assertThat(MediaRules.pageSize(10, 50, 200)).isEqualTo(10);
    }
}
