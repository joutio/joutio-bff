package com.joutio.bff.session.domain.event;

import com.joutio.bff.session.domain.identifier.HostIdentifier;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;

import java.time.Instant;
import java.util.Set;

/**
 * Les événements de l'agrégat des sessions d'un joueur. Chacun porte ce qu'il faut pour muter l'agrégat, puis les
 * éléments factuels observés sur l'agrégat au moment de la décision, que la mutation n'utilise pas : les autres
 * contextes en tirent leurs conséquences (présence du joueur, entrée et sortie d'une salle) sans relire les sessions.
 */
public sealed interface PlayerSessionsEvent extends DomainEvent {

    PlayerIdentifier playerId();

    /**
     * Une session s'est ouverte sur une instance.
     *
     * @param openSessions les sessions du joueur après l'ouverture
     */
    record SessionOpenedEvent(PlayerIdentifier playerId,
                              SessionIdentifier sessionId,
                              HostIdentifier host,
                              Instant openedAt,
                              int openSessions) implements PlayerSessionsEvent {
    }

    /**
     * Une session s'est abonnée à un canal de présence.
     *
     * @param heldBefore le joueur tenait déjà ce canal, par un autre abonnement de cette session ou d'une autre
     */
    record ChannelSubscribedEvent(PlayerIdentifier playerId,
                                  SessionIdentifier sessionId,
                                  SubscriptionIdentifier subscriptionId,
                                  SessionChannel channel,
                                  Instant subscribedAt,
                                  boolean heldBefore) implements PlayerSessionsEvent {
    }

    /**
     * Une session a retiré un abonnement.
     *
     * @param stillHeld le joueur tient encore ce canal par un autre abonnement
     */
    record ChannelUnsubscribedEvent(PlayerIdentifier playerId,
                                    SessionIdentifier sessionId,
                                    SubscriptionIdentifier subscriptionId,
                                    SessionChannel channel,
                                    Instant unsubscribedAt,
                                    boolean stillHeld) implements PlayerSessionsEvent {
    }

    /** La connexion d'une session est perdue : la session entre dans sa grâce. */
    record SessionDisconnectedEvent(PlayerIdentifier playerId,
                                    SessionIdentifier sessionId,
                                    Instant disconnectedAt) implements PlayerSessionsEvent {
    }

    /**
     * Une session s'est fermée avec ses abonnements.
     *
     * @param openSessions     les sessions du joueur après la fermeture
     * @param releasedChannels les canaux qu'aucune autre session du joueur ne tient plus
     */
    record SessionClosedEvent(PlayerIdentifier playerId,
                              SessionIdentifier sessionId,
                              Instant closedAt,
                              int openSessions,
                              Set<SessionChannel> releasedChannels) implements PlayerSessionsEvent {

        public SessionClosedEvent {
            releasedChannels = Set.copyOf(releasedChannels);
        }
    }
}
