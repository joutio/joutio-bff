package com.joutio.bff.session.domain.model;

import org.jmolecules.ddd.types.ValueObject;

/**
 * Un canal métier auquel une session peut s'abonner : une ressource identifiée par sa nature (salle, recherche
 * d'adversaire…). Le transport STOMP (destination {@code /topic/...}) et les identifiants d'abonnement sont traduits par
 * l'adaptateur entrant ; le domaine ne connaît que le canal typé.
 */
public sealed interface SessionChannel extends ValueObject permits RoomChannel, MatchmakingChannel {
}
