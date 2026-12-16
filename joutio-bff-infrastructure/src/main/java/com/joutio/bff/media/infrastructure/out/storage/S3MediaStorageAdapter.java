package com.joutio.bff.media.infrastructure.out.storage;

import com.joutio.bff.media.domain.model.MediaImage;
import com.joutio.bff.media.domain.model.MediaObject;
import com.joutio.bff.media.domain.model.MediaObjectCursor;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.domain.model.MediaObjectPage;
import com.joutio.bff.media.domain.model.MediaOrigin;
import com.joutio.bff.media.application.port.out.MediaStoragePort;
import com.joutio.bff.media.infrastructure.config.MediaProperties;
import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.util.List;
import java.util.Map;

/**
 * Adaptateur S3/MinIO : dépôt immuable des images normalisées (clé dérivée du sha256, donc un
 * même contenu écrase le même objet) avec `Cache-Control` long et métadonnée `sha256` (audit).
 */
@Component
@SecondaryAdapter
public class S3MediaStorageAdapter implements MediaStoragePort {

    private static final Logger logger = LoggerFactory.getLogger(S3MediaStorageAdapter.class);

    private final S3Client client;
    private final MediaProperties properties;

    public S3MediaStorageAdapter(S3Client client, MediaProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    @Override
    public void put(MediaObjectKey objectKey, MediaImage image) {
        try {
            client.putObject(
                    PutObjectRequest.builder()
                            .bucket(bucket())
                            .key(objectKey.value())
                            .contentType(image.format().contentType())
                            .cacheControl("public, max-age=31536000, immutable")
                            .metadata(Map.of("sha256", image.digest().value()))
                            .build(),
                    RequestBody.fromBytes(image.content()));
        } catch (RuntimeException e) {
            logger.error("Échec du dépôt média {} dans {}", objectKey.value(), bucket(), e);
            throw BffError.MEDIA_STORAGE_UNAVAILABLE.problem("dépôt de l'image impossible");
        }
    }

    @Override
    public void delete(MediaObjectKey objectKey) {
        try {
            client.deleteObject(DeleteObjectRequest.builder()
                    .bucket(bucket())
                    .key(objectKey.value())
                    .build());
        } catch (S3Exception e) {
            logger.error("Échec de la suppression média {} dans {}", objectKey.value(), bucket(), e);
            throw BffError.MEDIA_STORAGE_UNAVAILABLE.problem("suppression de l'image impossible");
        }
    }

    @Override
    public MediaObjectPage list(@Nullable MediaOrigin origin, @Nullable MediaObjectCursor cursor, int maxKeys) {
        try {
            ListObjectsV2Request.Builder request = ListObjectsV2Request.builder()
                    .bucket(bucket())
                    .maxKeys(maxKeys);
            if (origin != null) {
                request.prefix(origin.prefix());
            }
            if (cursor != null) {
                request.continuationToken(cursor.value());
            }
            ListObjectsV2Response response = client.listObjectsV2(request.build());
            List<MediaObject> objects = response.contents().stream()
                    .map(summary -> new MediaObject(new MediaObjectKey(summary.key()),
                            summary.size(),
                            summary.lastModified(),
                            summary.eTag()))
                    .toList();
            return new MediaObjectPage(objects, MediaObjectCursor.ofNullable(response.nextContinuationToken()));
        } catch (RuntimeException e) {
            logger.error("Échec du listing des objets média dans {}", bucket(), e);
            throw BffError.MEDIA_STORAGE_UNAVAILABLE.problem("listing du stockage impossible");
        }
    }

    @Override
    public boolean exists(MediaObjectKey objectKey) {
        try {
            client.headObject(HeadObjectRequest.builder()
                    .bucket(bucket())
                    .key(objectKey.value())
                    .build());
            return true;
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                return false;
            }
            logger.error("Échec de la vérification de l'objet média {} dans {}", objectKey.value(), bucket(), e);
            throw BffError.MEDIA_STORAGE_UNAVAILABLE.problem("vérification de l'image impossible");
        }
    }

    private String bucket() {
        String bucket = properties.s3().bucket();
        if (bucket == null || bucket.isBlank()) {
            throw BffError.MEDIA_STORAGE_UNAVAILABLE.problem("bucket média non configuré");
        }
        return bucket;
    }
}
