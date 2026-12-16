package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.command.SubscribeChannelCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Ouvrir un canal dans une session (écran affiché). */
@PrimaryPort
public interface SubscribeChannelUseCase {

    /** Abonne la session au canal ; une session inconnue ou un canal déjà tenu ne produit aucun effet. */
    void subscribe(SubscribeChannelCommand command);
}
