package com.joutio.bff.application.service.media;

import org.jmolecules.ddd.annotation.Service;
import com.joutio.bff.domain.model.MediaImage;
import com.joutio.bff.domain.model.MediaAsset;
import com.joutio.bff.domain.port.out.MediaStoragePort;
import com.joutio.bff.domain.port.out.MediaAssetRepositoryPort;
import com.joutio.bff.domain.model.MediaRightsDeclaration;

import com.joutio.bff.domain.exception.BffError;
import com.joutio.bff.domain.query.UploadedMedia;
import com.joutio.bff.application.config.MediaProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

/**
 * Upload d'images de la façade : validation/normalisation, déduplication par sha256, quota par
 * utilisateur, dépôt dans le stockage objet puis persistance de la référence ({@code media_asset}).
 * L'URL publique retournée est ensuite attachée aux entités métier via les endpoints existants
 * (`PUT .../image-url`, bannière).
 */
@Component
@Service
public class MediaService {

    private static final Logger logger = LoggerFactory.getLogger(MediaService.class);

    private final MediaProperties properties;
    private final MediaImageNormalizer normalizer;
    private final MediaStoragePort storage;
    private final MediaAssetRepositoryPort repository;

    public MediaService(MediaProperties properties,
                        MediaImageNormalizer normalizer,
                        MediaStoragePort storage,
                        MediaAssetRepositoryPort repository) {
        this.properties = properties;
        this.normalizer = normalizer;
        this.storage = storage;
        this.repository = repository;
    }

    public UploadedMedia upload(String userId, MultipartFile file) {
        return upload(userId, file, null);
    }

    /** Envoi avec la déclaration de droits de l'auteur ({@code null} : envoi sans déclaration, réservé au système). */
    public UploadedMedia upload(String userId, MultipartFile file, MediaRightsDeclaration declaration) {
        if (file == null || file.isEmpty()) {
            throw BffError.MEDIA_FILE_MISSING.problem();
        }
        if (file.getSize() > properties.maxFileSize().toBytes()) {
            throw BffError.MEDIA_TOO_LARGE.problem(
                    "fichier de " + file.getSize() + " octets (max " + properties.maxFileSize() + ")");
        }
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException e) {
            throw BffError.MEDIA_INVALID_IMAGE.problem("fichier illisible");
        }

        MediaImage image = normalizer.normalize(content);
        String sha256 = sha256(image.content());
        Optional<MediaAsset> existing = repository.findBySha256AndUploadedBy(sha256, userId);
        if (existing.isPresent()) {
            return toView(existing.get());
        }
        long bytes = image.content().length;
        if (repository.countByUploadedBy(userId) >= properties.maxAssetsPerUser()
                || repository.sumBytesByUploadedBy(userId) + bytes > properties.maxBytesPerUser().toBytes()) {
            throw BffError.MEDIA_QUOTA_EXCEEDED.problem(
                    "quota d'images atteint (max " + properties.maxAssetsPerUser() + " images / "
                            + properties.maxBytesPerUser() + ")");
        }

        String objectKey = "uploads/" + sha256.substring(0, 16) + image.extension();
        storage.put(objectKey, image.content(), image.contentType(), sha256);
        MediaAsset asset = new MediaAsset(UUID.randomUUID(), objectKey, urlFor(objectKey),
                image.contentType(), bytes, image.width(), image.height(), sha256, userId, Instant.now(),
                declaration == null ? null : declaration.declaredAt(),
                declaration == null ? null : declaration.termsVersion(),
                declaration == null ? null : declaration.sourceNote());
        repository.save(asset);
        logger.info("Image uploadée par {} : {} ({} octets, {}x{})", userId, objectKey, bytes,
                image.width(), image.height());
        return toView(asset);
    }

    /** Supprime toutes les images personnelles d'un compte (les objets partagés restent). */
    @org.springframework.transaction.annotation.Transactional
    public void deleteAllForUser(String userId) {
        for (MediaAsset asset : repository.findByUploadedBy(userId)) {
            repository.delete(asset);
            if (repository.countByObjectKey(asset.objectKey()) == 0) {
                try {
                    storage.delete(asset.objectKey());
                } catch (RuntimeException e) {
                    logger.warn("Objet média orphelin non supprimé : {}", asset.objectKey(), e);
                }
            }
        }
    }

    private String urlFor(String objectKey) {
        return properties.publicUrl(objectKey);
    }

    private static UploadedMedia toView(MediaAsset asset) {
        return new UploadedMedia(asset.id(), asset.url(), asset.contentType(), asset.sizeBytes(),
                asset.width(), asset.height());
    }

    private static String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }
}
