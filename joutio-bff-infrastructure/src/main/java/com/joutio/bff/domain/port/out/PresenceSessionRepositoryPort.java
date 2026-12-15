package com.joutio.bff.domain.port.out;

import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

/**
 * Sessions STOMP de présence, partagées par les pods : une par session et par portée (la connexion, ou un salon).
 * Chaque ouverture et chaque fermeture est décidée dans une transaction propre à la portée (joueur, ou joueur et
 * salon) : elle dit si c'était la première ou la dernière session de cette portée.
 */
@SecondaryPort
public interface PresenceSessionRepositoryPort {

    /** Une portée : le joueur connecté ({@code roomId} nul), ou le joueur dans un salon. */
    record Scope(String playerId, @Nullable String roomId) {
    }

    /** Une session ouverte, avec sa portée. */
    record Session(String sessionId, Scope scope) {
    }

    /** Ouvre la session ; vrai si c'est la première de sa portée. */
    boolean open(Session session, String instanceId, Instant at);

    /** Ferme la session ; vrai si elle existait et que c'était la dernière de sa portée. */
    boolean close(Session session);

    /** Les sessions ouvertes par une session STOMP, toutes portées. */
    List<Session> sessionsOf(String sessionId);

    /** Renouvelle les sessions du pod. */
    void renew(String instanceId, Instant at);

    /** Les sessions non renouvelées depuis {@code before} : un pod mort. */
    List<Session> staleSince(Instant before);

    /** Les sessions d'une incarnation précédente du pod, non renouvelées depuis {@code before}. */
    List<Session> leftBy(String instanceId, Instant before);
}
