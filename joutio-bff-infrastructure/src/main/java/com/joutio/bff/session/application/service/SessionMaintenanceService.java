package com.joutio.bff.session.application.service;

import com.joutio.bff.session.application.port.in.MaintainSessionsUseCase;
import com.joutio.bff.session.application.port.out.SessionEventPort;
import com.joutio.bff.session.application.port.out.SessionOwnershipPort;
import com.joutio.bff.session.application.port.out.Sessions;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.SessionReference;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.types.DomainEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Maintenance technique des sessions : renouvelle le bail de l'instance et ferme les sessions abandonnées en les
 * faisant passer par l'agrégat {@link com.joutio.bff.session.application.aggregate.PlayerSessions}, comme toute autre
 * fermeture.
 */
@Service
public class SessionMaintenanceService implements MaintainSessionsUseCase {

    private final Sessions sessions;
    private final SessionOwnershipPort ownership;
    private final SessionEventPort events;

    public SessionMaintenanceService(Sessions sessions, SessionOwnershipPort ownership, SessionEventPort events) {
        this.sessions = sessions;
        this.ownership = ownership;
        this.events = events;
    }

    @Override
    public void heartbeat() {
        ownership.heartbeat();
    }

    @Override
    public void closeAbandoned() {
        close(ownership.abandonedSessions());
    }

    @Override
    public void closePreviousIncarnation() {
        close(ownership.previousIncarnationSessions());
    }

    private void close(List<SessionReference> references) {
        for (Map.Entry<PlayerIdentifier, List<SessionIdentifier>> entry : groupByPlayer(references).entrySet()) {
            List<DomainEvent> facts = sessions.update(entry.getKey(), state -> {
                List<DomainEvent> closed = new ArrayList<>();
                for (SessionIdentifier sessionId : entry.getValue()) {
                    closed.addAll(state.close(sessionId));
                }
                return closed;
            });
            facts.forEach(events::publish);
        }
    }

    private static Map<PlayerIdentifier, List<SessionIdentifier>> groupByPlayer(List<SessionReference> references) {
        Map<PlayerIdentifier, List<SessionIdentifier>> grouped = new LinkedHashMap<>();
        for (SessionReference reference : references) {
            grouped.computeIfAbsent(reference.playerId(), _ -> new ArrayList<>()).add(reference.sessionId());
        }
        return grouped;
    }
}
