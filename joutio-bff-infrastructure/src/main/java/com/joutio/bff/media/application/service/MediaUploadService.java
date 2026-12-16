package com.joutio.bff.media.application.service;

import com.joutio.bff.media.application.aggregate.MediaAsset;
import com.joutio.bff.media.domain.command.PurgeUploaderMediaCommand;
import com.joutio.bff.media.domain.command.UploadMediaCommand;
import com.joutio.bff.media.domain.model.MediaImage;
import com.joutio.bff.media.domain.model.MediaObjectKey;
import com.joutio.bff.media.domain.model.MediaSettings;
import com.joutio.bff.media.domain.model.UploaderUsage;
import com.joutio.bff.media.application.port.in.PurgeUploaderMediaUseCase;
import com.joutio.bff.media.application.port.in.UploadMediaUseCase;
import com.joutio.bff.media.application.port.out.MediaAssets;
import com.joutio.bff.media.application.port.out.MediaImageNormalizerPort;
import com.joutio.bff.media.application.port.out.MediaStoragePort;
import com.joutio.bff.media.application.support.MediaInventory;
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
    private final MediaAssets assets;
    private final Clock clock;

    public MediaUploadService(MediaSettings settings,
                              MediaImageNormalizerPort normalizer,
                              MediaStoragePort storage,
                              MediaAssets assets,
                              Clock clock) {
        this.settings = settings;
        this.normalizer = normalizer;
        this.storage = storage;
        this.assets = assets;
        this.clock = clock;
    }

    @Override
    public UploadedMedia upload(UploadMediaCommand command) {
        settings.admit(command.rightsDeclaration(), command.file());
        MediaImage image = normalizer.normalize(command.file());
        Optional<MediaAsset> existing = assets.findByDigestAndUploader(image.digest(), command.uploadedBy());
        if (existing.isPresent()) {
            return MediaInventory.uploaded(existing.get());
        }
        List<MediaAsset> uploaded = assets.findByUploader(command.uploadedBy());
        UploaderUsage usage = MediaInventory.usageOf(command.uploadedBy(), uploaded);
        settings.quota().admit(usage, image.sizeBytes());

        MediaAsset asset = MediaAsset.upload(command,
                image,
                settings.publicBase(),
                Instant.now(clock));
        storage.put(asset.objectKey(), image);
        assets.save(asset);
        logger.info("Image déposée par {} : {} ({} octets, {}x{})",
                command.uploadedBy().value(),
                asset.objectKey().value(),
                asset.sizeBytes(),
                asset.dimensions().width(),
                asset.dimensions().height());
        return MediaInventory.uploaded(asset);
    }

    /** Un objet partagé avec un autre compte reste dans le bucket ; un échec du stockage laisse un orphelin. */
    @Override
    public void purge(PurgeUploaderMediaCommand command) {
        List<MediaObjectKey> orphans = assets.deleteByUploader(command.uploadedBy());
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
