package com.joutio.bff.media.application.port.in;

import com.joutio.bff.media.domain.command.MediaAssetCommand.UploadMediaCommand;
import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Déposer une image depuis l'app. */
@PrimaryPort
public interface UploadMediaUseCase {

    /** Normalise et range l'image, et rend son identifiant ; un contenu déjà déposé rend l'image existante. */
    MediaAssetIdentifier upload(UploadMediaCommand command);
}
