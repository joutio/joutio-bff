package com.joutio.bff.session.application.port.in;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Tenir les sessions partagées à jour : renouveler celles du pod, fermer celles des pods morts. */
@PrimaryPort
public interface RenewSessionsUseCase {

    /** Renouvelle les sessions du pod. */
    void renew();

    /** Ferme les sessions qu'aucun pod ne renouvelle plus. */
    void closeStale();

    /** Ferme toutes les sessions enregistrées par ce pod : au démarrage (incarnation précédente) et à l'arrêt. */
    void closePodSessions();
}
