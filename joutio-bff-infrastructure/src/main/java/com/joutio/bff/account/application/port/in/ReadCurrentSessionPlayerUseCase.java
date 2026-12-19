package com.joutio.bff.account.application.port.in;

import com.joutio.bff.account.domain.model.ReadCurrentSessionPlayerQuery;
import com.joutio.bff.account.domain.model.SessionPlayer;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Lire le joueur connecté tout de suite, sans attente : le même en HTTP et en STOMP. */
@PrimaryPort
public interface ReadCurrentSessionPlayerUseCase {

    /** {@code UNVERIFIED} tant que son compte n'est pas reçu. */
    SessionPlayer current(ReadCurrentSessionPlayerQuery query);
}
