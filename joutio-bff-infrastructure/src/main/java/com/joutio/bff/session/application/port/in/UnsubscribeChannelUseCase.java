package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.command.UnsubscribeChannelCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Fermer un canal d'une session (écran quitté). */
@PrimaryPort
public interface UnsubscribeChannelUseCase {

    /** Désabonne la session du canal ; une session ou un canal inconnus ne produisent aucun effet. */
    void unsubscribe(UnsubscribeChannelCommand command);
}
