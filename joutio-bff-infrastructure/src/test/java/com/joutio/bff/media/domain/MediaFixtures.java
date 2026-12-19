package com.joutio.bff.media.domain;

import com.joutio.bff.media.application.aggregate.MediaAsset;
import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import com.joutio.bff.media.domain.model.ImageDimensions;
import com.joutio.bff.media.domain.model.MediaDigest;
import com.joutio.bff.media.domain.model.MediaFormat;
import com.joutio.bff.media.domain.model.MediaObject;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.domain.model.MediaRightsDeclaration;
import com.joutio.bff.media.infrastructure.config.MediaProperties;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import org.springframework.util.unit.DataSize;

import java.time.Instant;

/** Images et configuration de test. */
public final class MediaFixtures {

    public static final String PUBLIC_BASE = "https://media.example.test/joutio-media/";
    public static final UserIdentifier UPLOADER = new UserIdentifier("user-1");
    public static final Instant AT = Instant.parse("2026-10-13T08:00:00Z");

    private MediaFixtures() {
    }

    public static MediaProperties properties(DataSize maxFileSize,
                                             int maxDimension,
                                             long maxAssetsPerUser,
                                             DataSize maxBytesPerUser,
                                             boolean requireRightsDeclaration) {
        return new MediaProperties(
                PUBLIC_BASE,
                new MediaProperties.S3("http://localhost:9000", "us-east-1", "joutio-media", "key", "secret", true),
                maxFileSize,
                maxDimension,
                8000,
                40_000_000L,
                0.85,
                maxAssetsPerUser,
                maxBytesPerUser,
                requireRightsDeclaration);
    }

    public static MediaProperties properties() {
        return properties(DataSize.ofMegabytes(5), 1600, 200, DataSize.ofMegabytes(100), true);
    }

    public static MediaAsset asset(String objectKey) {
        return MediaAsset.restore(MediaAssetIdentifier.random(),
                0,
                UPLOADER,
                new MediaObjectKey(objectKey),
                new MediaUrl(PUBLIC_BASE + objectKey),
                MediaFormat.JPEG,
                100,
                new ImageDimensions(100, 50),
                new MediaDigest("sha"),
                AT,
                new MediaRightsDeclaration(AT, "2026-11-15", "Photo personnelle"));
    }

    public static MediaObject object(String objectKey, long sizeBytes) {
        return new MediaObject(new MediaObjectKey(objectKey), sizeBytes, AT, "etag-" + objectKey);
    }
}
