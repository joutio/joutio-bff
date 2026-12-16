package com.joutio.bff.session.application.port.out;

import com.joutio.bff.session.application.aggregate.Session;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.PresenceChannel;
import com.joutio.bff.session.domain.model.SessionInstance;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.jmolecules.ddd.types.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Les sessions de tous les pods. */
@SecondaryPort
public interface Sessions extends Repository<Session, SessionIdentifier> {

    Optional<Session> findById(SessionIdentifier id);

    void save(Session session);

    void delete(Session session);

    /** Les sessions non renouvelées depuis {@code before}. */
    List<Session> findStale(Instant before);

    List<Session> findByPod(SessionInstance pod);

    /** Renouvelle les sessions du pod. */
    void renew(SessionInstance pod, Instant at);

    int countByPlayer(PlayerIdentifier playerId);

    /** Les abonnements des sessions du joueur à ce canal. */
    int countByPlayerAndChannel(PlayerIdentifier playerId, PresenceChannel channel);
}
