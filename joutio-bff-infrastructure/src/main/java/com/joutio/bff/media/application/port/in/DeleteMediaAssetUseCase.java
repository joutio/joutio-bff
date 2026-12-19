package com.joutio.bff.media.application.port.in;

import com.joutio.bff.media.domain.command.MediaAssetCommand.DeleteMediaAssetCommand;
import com.joutio.bff.media.domain.identifier.MediaAssetIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Supprimer une ligne {@code media_asset} depuis la console, sans toucher à l'objet du bucket. */
@PrimaryPort
public interface DeleteMediaAssetUseCase {

    /** Supprime la ligne et rend son identifiant ; absente : {@code 404}. */
    MediaAssetIdentifier delete(DeleteMediaAssetCommand command);
}
