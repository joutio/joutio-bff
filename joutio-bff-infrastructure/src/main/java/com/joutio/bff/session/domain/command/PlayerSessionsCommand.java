package com.joutio.bff.session.domain.command;

import com.joutio.bff.session.domain.identifier.HostIdentifier;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.architecture.cqrs.Command;

import java.time.Instant;

/** Les commandes de l'agrégat des sessions d'un joueur : chacune nomme le joueur et porte ses instants. */
public sealed interface PlayerSessionsCommand {

    PlayerIdentifier playerId();

    /** Ouvrir la session d'une connexion STOMP, portée par une instance du BFF. */
    @Command
    record OpenSessionCommand(PlayerIdentifier playerId,
                              SessionIdentifier sessionId,
                              HostIdentifier host,
                              Instant openedAt) implements PlayerSessionsCommand {
    }

    /** Abonner une session connectée à un canal de présence. */
    @Command
    record SubscribeChannelCommand(PlayerIdentifier playerId,
                                   SessionIdentifier sessionId,
                                   SubscriptionIdentifier subscriptionId,
                                   SessionChannel channel,
                                   Instant subscribedAt) implements PlayerSessionsCommand {
    }

    /** Retirer un abonnement d'une session. */
    @Command
    record UnsubscribeChannelCommand(PlayerIdentifier playerId,
                                     SessionIdentifier sessionId,
                                     SubscriptionIdentifier subscriptionId,
                                     Instant unsubscribedAt) implements PlayerSessionsCommand {
    }

    /** La connexion d'une session est perdue : la session entre dans sa grâce. */
    @Command
    record DisconnectSessionCommand(PlayerIdentifier playerId,
                                    SessionIdentifier sessionId,
                                    Instant disconnectedAt) implements PlayerSessionsCommand {
    }

    /** Fermer une session déconnectée dont la grâce est échue à {@code at} ; sinon, sans effet. */
    @Command
    record CloseSessionCommand(PlayerIdentifier playerId,
                               SessionIdentifier sessionId,
                               Instant at) implements PlayerSessionsCommand {
    }

    /** Fermer, sans grâce, les sessions du joueur portées par une instance qui ne les porte plus. */
    @Command
    record AbandonSessionsCommand(PlayerIdentifier playerId,
                                  HostIdentifier host,
                                  Instant at) implements PlayerSessionsCommand {
    }
}
