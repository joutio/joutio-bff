package com.joutio.bff.presence.domain.port.in;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Tenir la présence partagée à jour : renouveler les sessions du pod, balayer celles des pods morts. */
@PrimaryPort
public interface RenewPresenceSessionsUseCase {

    /** Renouvelle les sessions du pod. */
    void renew();

    /** Ferme les sessions des pods morts (sortie {@code OFFLINE}). */
    void sweep();
}
