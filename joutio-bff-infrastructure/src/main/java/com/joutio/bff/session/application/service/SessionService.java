package com.joutio.bff.session.application.service;

import com.joutio.bff.session.application.aggregate.PlayerSessions;
import com.joutio.bff.session.application.port.in.AbandonExpiredHostsUseCase;
import com.joutio.bff.session.application.port.in.AbandonHostUseCase;
import com.joutio.bff.session.application.port.in.CheckChannelSubscriptionUseCase;
import com.joutio.bff.session.application.port.in.CloseSessionUseCase;
import com.joutio.bff.session.application.port.in.DisconnectSessionUseCase;
import com.joutio.bff.session.application.port.in.OpenSessionUseCase;
import com.joutio.bff.session.application.port.in.RenewHostLeaseUseCase;
import com.joutio.bff.session.application.port.in.SubscribeChannelUseCase;
import com.joutio.bff.session.application.port.in.UnsubscribeChannelUseCase;
import com.joutio.bff.session.application.port.out.HostLeasePort;
import com.joutio.bff.session.application.port.out.SessionEventPort;
import com.joutio.bff.session.application.port.out.Sessions;
import com.joutio.bff.session.domain.command.AbandonExpiredHostsCommand;
import com.joutio.bff.session.domain.command.AbandonHostCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.AbandonSessionsCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.CloseSessionCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.DisconnectSessionCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.OpenSessionCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.SubscribeChannelCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.UnsubscribeChannelCommand;
import com.joutio.bff.session.domain.command.RenewHostLeaseCommand;
import com.joutio.bff.session.domain.event.PlayerSessionsEvent;
import com.joutio.bff.session.domain.identifier.HostIdentifier;
import com.joutio.bff.session.domain.model.CheckChannelSubscriptionQuery;
import com.joutio.bff.shared.application.support.AggregateCommandLoop;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.annotation.Service;

import java.time.Instant;

/**
 * Les sessions STOMP des joueurs : chaque commande passe par la boucle commune (charger l'agrégat du joueur, le faire
 * décider, l'enregistrer, publier ses événements) ; la maintenance renouvelle le bail de l'instance et ferme les
 * sessions des instances qui ne les portent plus, joueur par joueur, par la même boucle.
 */
@Service
public class SessionService implements OpenSessionUseCase,
        SubscribeChannelUseCase,
        UnsubscribeChannelUseCase,
        DisconnectSessionUseCase,
        CloseSessionUseCase,
        RenewHostLeaseUseCase,
        AbandonHostUseCase,
        AbandonExpiredHostsUseCase,
        CheckChannelSubscriptionUseCase {

    private final Sessions sessions;
    private final HostLeasePort leases;
    private final AggregateCommandLoop<PlayerSessions, PlayerIdentifier, PlayerSessionsEvent> commands;

    public SessionService(Sessions sessions, HostLeasePort leases, SessionEventPort events) {
        this.sessions = sessions;
        this.leases = leases;
        this.commands = new AggregateCommandLoop<>(
                playerId -> sessions.findById(playerId).orElseGet(() -> PlayerSessions.empty(playerId)),
                sessions::save,
                PlayerSessions::pendingEvents,
                events::publish);
    }

    @Override
    public PlayerIdentifier open(OpenSessionCommand command) {
        return commands.execute(command.playerId(), aggregate -> aggregate.handle(command));
    }

    @Override
    public PlayerIdentifier subscribe(SubscribeChannelCommand command) {
        return commands.execute(command.playerId(), aggregate -> aggregate.handle(command));
    }

    @Override
    public PlayerIdentifier unsubscribe(UnsubscribeChannelCommand command) {
        return commands.execute(command.playerId(), aggregate -> aggregate.handle(command));
    }

    @Override
    public PlayerIdentifier disconnect(DisconnectSessionCommand command) {
        return commands.execute(command.playerId(), aggregate -> aggregate.handle(command));
    }

    @Override
    public PlayerIdentifier close(CloseSessionCommand command) {
        return commands.execute(command.playerId(), aggregate -> aggregate.handle(command));
    }

    @Override
    public void renew(RenewHostLeaseCommand command) {
        leases.renew(command.host(), command.at());
    }

    @Override
    public void abandon(AbandonHostCommand command) {
        abandon(command.host(), command.at());
    }

    @Override
    public void abandonExpired(AbandonExpiredHostsCommand command) {
        leases.expiredHosts(command.at()).forEach(host -> abandon(host, command.at()));
    }

    @Override
    public boolean isSubscribed(CheckChannelSubscriptionQuery query) {
        return sessions.findById(query.playerId())
                .map(aggregate -> aggregate.holds(query.channel()))
                .orElse(false);
    }

    private void abandon(HostIdentifier host, Instant at) {
        for (PlayerIdentifier playerId : sessions.findPlayersHostedBy(host)) {
            AbandonSessionsCommand command = new AbandonSessionsCommand(playerId, host, at);
            commands.execute(playerId, aggregate -> aggregate.handle(command));
        }
    }
}
