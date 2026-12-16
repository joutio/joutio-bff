package com.joutio.bff.media.application.port.in;

import com.joutio.bff.media.domain.command.UploadMediaCommand;
import com.joutio.bff.media.domain.query.UploadedMedia;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Déposer une image : validée, normalisée, dédupliquée par empreinte, comptée dans le quota du joueur. */
@PrimaryPort
public interface UploadMediaUseCase {

    /** L'image stockée ; un contenu déjà déposé par le même joueur rend l'image existante. */
    UploadedMedia upload(UploadMediaCommand command);
}
