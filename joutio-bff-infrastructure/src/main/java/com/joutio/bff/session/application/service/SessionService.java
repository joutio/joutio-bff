package com.joutio.bff.session.application.service;

import com.joutio.bff.session.application.aggregate.Session;
import com.joutio.bff.session.application.port.in.CheckChannelSubscriptionUseCase;
import com.joutio.bff.session.application.port.in.CloseSessionUseCase;
import com.joutio.bff.session.application.port.in.OpenSessionUseCase;
import com.joutio.bff.session.application.port.in.RenewSessionsUseCase;
import com.joutio.bff.session.application.port.in.SubscribeChannelUseCase;
import com.joutio.bff.session.application.port.in.UnsubscribeChannelUseCase;
import com.joutio.bff.session.application.port.out.PlayerPresencePort;
import com.joutio.bff.session.application.port.out.SessionEventPort;
import com.joutio.bff.session.application.port.out.Sessions;
import com.joutio.bff.session.domain.event.ChannelSubscribed;
import com.joutio.bff.session.domain.event.ChannelUnsubscribed;
import com.joutio.bff.session.domain.event.SessionClosed;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.PresenceChannel;
import com.joutio.bff.session.domain.model.SessionInstance;
import com.joutio.bff.session.domain.model.SessionRules;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.annotation.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Les sessions STOMP des joueurs : chaque connexion est une {@link Session} enregistrée. Le joueur est en ligne tant
 * qu'il a une session ; les canaux de présence ouverts et fermés partent en événements, avec, pour le joueur, le
 * premier et le dernier.
 */
@Service
public class SessionService implements OpenSessionUseCase,
        CloseSessionUseCase,
        SubscribeChannelUseCase,
        UnsubscribeChannelUseCase,
        RenewSessionsUseCase,
        CheckChannelSubscriptionUseCase {

    private final Sessions sessions;
    private final SessionEventPort events;
    private final PlayerPresencePort players;
    private final SessionInstance pod;
    private final Clock clock;

    public SessionService(Sessions sessions,
                          SessionEventPort events,
                          PlayerPresencePort players,
                          SessionInstance pod,
                          Clock clock) {
        this.sessions = sessions;
        this.events = events;
        this.players = players;
        this.pod = pod;
        this.clock = clock;
    }

    @Override
    public void open(SessionIdentifier sessionId, PlayerIdentifier playerId) {
        Instant now = clock.instant();
        sessions.save(Session.open(sessionId, playerId, pod, now));
        players.markOnline(playerId, now);
    }

    @Override
    public void subscribe(SessionIdentifier sessionId, SubscriptionIdentifier subscriptionId, PresenceChannel channel) {
        sessions.findById(sessionId).ifPresent(session -> {
            session.subscribe(subscriptionId, channel);
            sessions.save(session);
            boolean first = sessions.countByPlayerAndChannel(session.playerId(), channel) == 1;
            events.publish(new ChannelSubscribed(session.playerId(), channel, first));
        });
    }

    @Override
    public void unsubscribe(SessionIdentifier sessionId, SubscriptionIdentifier subscriptionId) {
        sessions.findById(sessionId).ifPresent(session -> {
            Optional<PresenceChannel> closed = session.unsubscribe(subscriptionId);
            closed.ifPresent(channel -> {
                sessions.save(session);
                boolean last = sessions.countByPlayerAndChannel(session.playerId(), channel) == 0;
                events.publish(new ChannelUnsubscribed(session.playerId(), channel, last));
            });
        });
    }

    @Override
    public void close(SessionIdentifier sessionId) {
        sessions.findById(sessionId).ifPresent(this::close);
    }

    @Override
    public boolean isSubscribed(PlayerIdentifier playerId, PresenceChannel channel) {
        return sessions.countByPlayerAndChannel(playerId, channel) > 0;
    }

    @Override
    public void renew() {
        sessions.renew(pod, clock.instant());
    }

    @Override
    public void closeStale() {
        Instant before = clock.instant().minus(SessionRules.SESSION_TTL);
        sessions.findStale(before).forEach(this::close);
    }

    @Override
    public void closePodSessions() {
        sessions.findByPod(pod).forEach(this::close);
    }

    private void close(Session session) {
        PlayerIdentifier playerId = session.playerId();
        sessions.delete(session);
        List<PresenceChannel> leftChannels = session.channels().stream()
                .filter(channel -> sessions.countByPlayerAndChannel(playerId, channel) == 0)
                .toList();
        events.publish(new SessionClosed(playerId, leftChannels));
        if (sessions.countByPlayer(playerId) == 0) {
            players.markOffline(playerId, clock.instant());
        }
    }
}
