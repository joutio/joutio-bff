package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.command.PlayerSessionsCommand.UnsubscribeChannelCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Retirer un abonnement d'une session (écran quitté). */
@PrimaryPort
public interface UnsubscribeChannelUseCase {

    /** Retire l'abonnement ; une session ou un abonnement inconnus ne changent rien. */
    PlayerIdentifier unsubscribe(UnsubscribeChannelCommand command);
}
