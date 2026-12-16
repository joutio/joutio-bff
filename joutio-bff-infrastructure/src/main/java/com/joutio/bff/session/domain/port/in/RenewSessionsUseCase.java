package com.joutio.bff.session.domain.port.in;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Tenir les sessions partagées à jour : renouveler celles du pod, balayer celles des pods morts. */
@PrimaryPort
public interface RenewSessionsUseCase {

    /** Renouvelle les sessions du pod. */
    void renew();

    /** Ferme les sessions des pods morts (sortie {@code OFFLINE}). */
    void sweep();
}
