package com.joutio.bff.session.application.port.in;

import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Savoir si un joueur a encore au moins une session STOMP ouverte. */
@PrimaryPort
public interface CheckPlayerSessionsUseCase {

    boolean hasSessions(PlayerIdentifier playerId);
}
