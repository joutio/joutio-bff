package com.joutio.bff.presence.domain.port.out;

import com.joutio.bff.presence.domain.identifier.PresenceSessionIdentifier;
import com.joutio.bff.presence.domain.model.PresenceInstance;
import com.joutio.bff.presence.domain.model.PresenceSession;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.time.Instant;
import java.util.List;

/**
 * Sessions STOMP de présence, partagées par les pods : une par session et par portée (la connexion, ou un salon).
 * Chaque ouverture et chaque fermeture est décidée dans une transaction propre à la portée (joueur, ou joueur et
 * salon) : elle dit si c'était la première ou la dernière session de cette portée.
 */
@SecondaryPort
public interface PresenceSessionRepositoryPort {

    /** Ouvre la session ; vrai si c'est la première de sa portée. */
    boolean open(PresenceSession session, PresenceInstance instance, Instant at);

    /** Ferme la session ; vrai si elle existait et que c'était la dernière de sa portée. */
    boolean close(PresenceSession session);

    /** Les sessions ouvertes par une session STOMP, toutes portées. */
    List<PresenceSession> sessionsOf(PresenceSessionIdentifier sessionId);

    /** Renouvelle les sessions du pod. */
    void renew(PresenceInstance instance, Instant at);

    /** Les sessions non renouvelées depuis {@code before} : un pod mort. */
    List<PresenceSession> staleSince(Instant before);

    /** Les sessions d'une incarnation précédente du pod, non renouvelées depuis {@code before}. */
    List<PresenceSession> leftBy(PresenceInstance instance, Instant before);
}
