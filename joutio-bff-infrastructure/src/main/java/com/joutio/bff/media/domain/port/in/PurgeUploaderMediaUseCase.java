package com.joutio.bff.media.domain.port.in;

import com.joutio.bff.media.domain.command.PurgeUploaderMediaCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Effacer les images personnelles d'un compte supprimé. */
@PrimaryPort
public interface PurgeUploaderMediaUseCase {

    void purge(PurgeUploaderMediaCommand command);
}
