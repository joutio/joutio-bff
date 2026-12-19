package com.joutio.bff.session.application.port.out;

import com.joutio.bff.session.application.aggregate.PlayerSessions;
import com.joutio.bff.session.domain.identifier.HostIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.jmolecules.ddd.types.Repository;

import java.util.List;
import java.util.Optional;

/** Les sessions des joueurs, un agrégat par joueur, enregistré entier. */
@SecondaryPort
public interface Sessions extends Repository<PlayerSessions, PlayerIdentifier> {

    /** Les sessions enregistrées du joueur, à leur version. */
    Optional<PlayerSessions> findById(PlayerIdentifier playerId);

    /**
     * Enregistre l'agrégat entier si sa version est encore celle lue (absente : jamais enregistré) ; sinon
     * {@code BffError.AGGREGATE_VERSION_CONFLICT}.
     */
    void save(PlayerSessions sessions);

    /** Les joueurs qui ont au moins une session portée par cette instance. */
    List<PlayerIdentifier> findPlayersHostedBy(HostIdentifier host);
}
