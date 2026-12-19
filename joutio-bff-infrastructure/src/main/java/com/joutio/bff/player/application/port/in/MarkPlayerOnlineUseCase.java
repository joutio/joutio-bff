package com.joutio.bff.player.application.port.in;

import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOnlineCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Passer un joueur en ligne chez le service player (sa première session vient de s'ouvrir). */
@PrimaryPort
public interface MarkPlayerOnlineUseCase {

    /** Envoie la présence, sans attente ; la commande est idempotente chez player. */
    void markOnline(MarkPlayerOnlineCommand command);
}
