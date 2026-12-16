package com.joutio.bff.media.application.port.in;

import com.joutio.bff.media.domain.command.DeleteMediaAssetCommand;
import com.joutio.bff.media.domain.query.AdminMediaDeleteResult;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Supprimer une ligne {@code media_asset} orpheline, depuis la console. */
@PrimaryPort
public interface DeleteMediaAssetUseCase {

    AdminMediaDeleteResult delete(DeleteMediaAssetCommand command);
}
