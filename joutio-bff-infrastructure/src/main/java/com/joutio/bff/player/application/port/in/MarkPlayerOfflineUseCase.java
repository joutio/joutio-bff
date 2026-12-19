package com.joutio.bff.player.application.port.in;

import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOfflineCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Passer un joueur hors ligne chez le service player (sa dernière session vient de se fermer). */
@PrimaryPort
public interface MarkPlayerOfflineUseCase {

    /** Envoie la présence, sans attente ; la commande est idempotente chez player. */
    void markOffline(MarkPlayerOfflineCommand command);
}
