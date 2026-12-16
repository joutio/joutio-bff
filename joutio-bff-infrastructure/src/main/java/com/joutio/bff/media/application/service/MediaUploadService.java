package com.joutio.bff.media.application.service;

import com.joutio.bff.media.application.aggregate.MediaAssetAggregate;
import com.joutio.bff.media.domain.command.PurgeUploaderMediaCommand;
import com.joutio.bff.media.domain.command.UploadMediaCommand;
import com.joutio.bff.media.domain.model.MediaAssetSnapshot;
import com.joutio.bff.media.domain.model.MediaImage;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.domain.model.MediaSettings;
import com.joutio.bff.media.domain.model.UploaderUsage;
import com.joutio.bff.media.domain.port.in.PurgeUploaderMediaUseCase;
import com.joutio.bff.media.domain.port.in.UploadMediaUseCase;
import com.joutio.bff.media.domain.port.out.MediaAssetRepositoryPort;
import com.joutio.bff.media.domain.port.out.MediaImageNormalizerPort;
import com.joutio.bff.media.domain.port.out.MediaStoragePort;
import com.joutio.bff.media.domain.query.UploadedMedia;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Images des joueurs : dépôt (déclaration de droits, taille, normalisation, déduplication par empreinte, quota, dépôt
 * dans le bucket puis enregistrement de la ligne) et effacement à la suppression du compte. L'URL rendue est ensuite
 * attachée aux entités par les commandes d'image et de bannière.
 */
@Service
public class MediaUploadService implements UploadMediaUseCase, PurgeUploaderMediaUseCase {

    private static final Logger logger = LoggerFactory.getLogger(MediaUploadService.class);

    private final MediaSettings settings;
    private final MediaImageNormalizerPort normalizer;
    private final MediaStoragePort storage;
    private final MediaAssetRepositoryPort repository;
    private final Clock clock;

    public MediaUploadService(MediaSettings settings,
                              MediaImageNormalizerPort normalizer,
                              MediaStoragePort storage,
                              MediaAssetRepositoryPort repository,
                              Clock clock) {
        this.settings = settings;
        this.normalizer = normalizer;
        this.storage = storage;
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    public UploadedMedia upload(UploadMediaCommand command) {
        settings.admit(command.rightsDeclaration(), command.file());
        MediaImage image = normalizer.normalize(command.file());
        Optional<MediaAssetSnapshot> existing = repository.findByDigestAndUploader(image.digest(), command.uploadedBy());
        if (existing.isPresent()) {
            return UploadedMedia.of(existing.get());
        }
        UploaderUsage usage = UploaderUsage.of(command.uploadedBy(), repository.findByUploader(command.uploadedBy()));
        settings.quota().admit(usage, image.sizeBytes());

        MediaAssetAggregate asset = MediaAssetAggregate.upload(command,
                image,
                settings.publicBase(),
                Instant.now(clock));
        storage.put(asset.objectKey(), image);
        MediaAssetSnapshot snapshot = asset.snapshot();
        repository.save(snapshot);
        logger.info("Image déposée par {} : {} ({} octets, {}x{})",
                command.uploadedBy().value(),
                snapshot.objectKey().value(),
                snapshot.sizeBytes(),
                snapshot.dimensions().width(),
                snapshot.dimensions().height());
        return UploadedMedia.of(snapshot);
    }

    /** Un objet partagé avec un autre compte reste dans le bucket ; un échec du stockage laisse un orphelin. */
    @Override
    public void purge(PurgeUploaderMediaCommand command) {
        List<MediaObjectKey> orphans = repository.deleteByUploader(command.uploadedBy());
        for (MediaObjectKey objectKey : orphans) {
            deleteObjectQuietly(objectKey);
        }
    }

    private void deleteObjectQuietly(MediaObjectKey objectKey) {
        try {
            storage.delete(objectKey);
        } catch (RuntimeException e) {
            logger.warn("Objet média orphelin non supprimé : {}", objectKey.value(), e);
        }
    }
}
