package com.joutio.bff.player.application.port.out;

import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOfflineCommand;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOnlineCommand;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** La présence du joueur chez le service player (idempotente). Sans attente. */
@SecondaryPort
public interface PlayerPresencePort {

    void markOnline(MarkPlayerOnlineCommand command);

    void markOffline(MarkPlayerOfflineCommand command);
}
