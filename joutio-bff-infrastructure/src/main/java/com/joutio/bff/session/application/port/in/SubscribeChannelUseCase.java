package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.command.PlayerSessionsCommand.SubscribeChannelCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Abonner une session à un canal de présence (écran affiché). */
@PrimaryPort
public interface SubscribeChannelUseCase {

    /** Abonne la session ; une session inconnue ou déconnectée, ou un abonnement déjà connu, ne change rien. */
    PlayerIdentifier subscribe(SubscribeChannelCommand command);
}
