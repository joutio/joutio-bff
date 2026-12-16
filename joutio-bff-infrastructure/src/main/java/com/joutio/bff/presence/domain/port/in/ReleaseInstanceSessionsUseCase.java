package com.joutio.bff.presence.domain.port.in;

import com.joutio.bff.presence.domain.model.PresenceInstance;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.time.Instant;

/** Fermer les sessions du pod : celles d'une incarnation précédente au démarrage, toutes à l'arrêt. */
@PrimaryPort
public interface ReleaseInstanceSessionsUseCase {

    /** Le pod courant. */
    PresenceInstance instance();

    /** Ferme les sessions laissées par une incarnation du pod antérieure à {@code startedAt}. */
    void closeEarlierIncarnation(Instant startedAt);

    /** Arrêt propre du pod : toutes ses sessions se ferment tout de suite. */
    void closeInstance();
}
