package com.joutio.bff.session.application.service;

import com.joutio.bff.session.application.aggregate.PlayerSessions;
import com.joutio.bff.session.application.port.in.CheckChannelSubscriptionUseCase;
import com.joutio.bff.session.application.port.in.CheckPlayerSessionsUseCase;
import com.joutio.bff.session.application.port.in.CloseSessionUseCase;
import com.joutio.bff.session.application.port.in.OpenSessionUseCase;
import com.joutio.bff.session.application.port.in.SubscribeChannelUseCase;
import com.joutio.bff.session.application.port.in.UnsubscribeChannelUseCase;
import com.joutio.bff.session.application.port.out.SessionEventPort;
import com.joutio.bff.session.application.port.out.Sessions;
import com.joutio.bff.session.domain.command.CloseSessionCommand;
import com.joutio.bff.session.domain.command.OpenSessionCommand;
import com.joutio.bff.session.domain.command.SubscribeChannelCommand;
import com.joutio.bff.session.domain.command.UnsubscribeChannelCommand;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.types.DomainEvent;

import java.util.List;

/**
 * Les sessions STOMP des joueurs : chaque opération met à jour atomiquement les sessions d'un joueur et publie les
 * faits que l'agrégat {@link PlayerSessions} a produits. Les autres contextes interprètent ces faits avec leurs
 * propres règles et les lectures du contexte session.
 */
@Service
public class SessionService implements OpenSessionUseCase,
        CloseSessionUseCase,
        SubscribeChannelUseCase,
        UnsubscribeChannelUseCase,
        CheckChannelSubscriptionUseCase,
        CheckPlayerSessionsUseCase {

    private final Sessions sessions;
    private final SessionEventPort events;

    public SessionService(Sessions sessions, SessionEventPort events) {
        this.sessions = sessions;
        this.events = events;
    }

    @Override
    public void open(OpenSessionCommand command) {
        publish(sessions.update(command.playerId(), state -> state.open(command.sessionId())));
    }

    @Override
    public void subscribe(SubscribeChannelCommand command) {
        publish(sessions.update(command.playerId(), state ->
                state.subscribe(command.sessionId(), command.channel())));
    }

    @Override
    public void unsubscribe(UnsubscribeChannelCommand command) {
        publish(sessions.update(command.playerId(), state ->
                state.unsubscribe(command.sessionId(), command.channel())));
    }

    @Override
    public void close(CloseSessionCommand command) {
        publish(sessions.update(command.playerId(), state -> state.close(command.sessionId())));
    }

    @Override
    public boolean isSubscribed(PlayerIdentifier playerId, SessionChannel channel) {
        return sessions.isSubscribed(playerId, channel);
    }

    @Override
    public boolean hasSessions(PlayerIdentifier playerId) {
        return sessions.hasSessions(playerId);
    }

    private void publish(List<DomainEvent> facts) {
        facts.forEach(events::publish);
    }
}
