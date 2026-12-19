package com.joutio.bff.session.infrastructure.in.websocket;

import com.joutio.bff.session.application.port.in.CloseSessionUseCase;
import com.joutio.bff.session.application.port.in.DisconnectSessionUseCase;
import com.joutio.bff.session.application.port.in.OpenSessionUseCase;
import com.joutio.bff.session.application.port.in.SubscribeChannelUseCase;
import com.joutio.bff.session.application.port.in.UnsubscribeChannelUseCase;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.CloseSessionCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.DisconnectSessionCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.OpenSessionCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.SubscribeChannelCommand;
import com.joutio.bff.session.domain.command.PlayerSessionsCommand.UnsubscribeChannelCommand;
import com.joutio.bff.session.domain.identifier.HostIdentifier;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.bff.session.domain.model.SessionRules;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PreDestroy;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.web.socket.messaging.SessionUnsubscribeEvent;

import java.security.Principal;
import java.time.Clock;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Le cycle de vie STOMP traduit en commandes de session, sans règle ni état : {@code CONNECT} ouvre la session sur
 * l'instance courante, un {@code SUBSCRIBE} à un canal de présence l'abonne, un {@code UNSUBSCRIBE} retire
 * l'abonnement, un {@code DISCONNECT} la déconnecte et demande sa fermeture une fois la grâce
 * ({@link SessionRules#DISCONNECT_GRACE}) passée : c'est l'agrégat qui juge. Le joueur est le {@code Principal} posé
 * par le SDK au {@code CONNECT} (son identifiant est celui du joueur). La maintenance des instances vit dans
 * {@code SessionMaintenanceScheduler}.
 */
@Component
@PrimaryAdapter
public class SessionStompListener {

    private static final Logger logger = LoggerFactory.getLogger(SessionStompListener.class);

    private final OpenSessionUseCase openSession;
    private final SubscribeChannelUseCase subscribeChannel;
    private final UnsubscribeChannelUseCase unsubscribeChannel;
    private final DisconnectSessionUseCase disconnectSession;
    private final CloseSessionUseCase closeSession;
    private final HostIdentifier host;
    private final Clock clock;
    private final ScheduledExecutorService scheduler;
    /** Sessions STOMP ouvertes sur ce pod (gauge {@code joutio_bff_stomp_sessions}). */
    private final AtomicLong openSessions = new AtomicLong();

    @Autowired
    public SessionStompListener(OpenSessionUseCase openSession,
                                SubscribeChannelUseCase subscribeChannel,
                                UnsubscribeChannelUseCase unsubscribeChannel,
                                DisconnectSessionUseCase disconnectSession,
                                CloseSessionUseCase closeSession,
                                HostIdentifier host,
                                MeterRegistry meterRegistry) {
        this(openSession, subscribeChannel, unsubscribeChannel, disconnectSession, closeSession, host, meterRegistry,
                Clock.systemUTC());
    }

    SessionStompListener(OpenSessionUseCase openSession,
                         SubscribeChannelUseCase subscribeChannel,
                         UnsubscribeChannelUseCase unsubscribeChannel,
                         DisconnectSessionUseCase disconnectSession,
                         CloseSessionUseCase closeSession,
                         HostIdentifier host,
                         MeterRegistry meterRegistry,
                         Clock clock) {
        this.openSession = openSession;
        this.subscribeChannel = subscribeChannel;
        this.unsubscribeChannel = unsubscribeChannel;
        this.disconnectSession = disconnectSession;
        this.closeSession = closeSession;
        this.host = host;
        this.clock = clock;
        Gauge.builder("joutio.bff.stomp.sessions", openSessions, AtomicLong::get)
                .description("Sessions STOMP ouvertes sur ce pod")
                .register(meterRegistry);
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "player-session-close");
            thread.setDaemon(true);
            return thread;
        });
    }

    @EventListener
    public void onConnected(SessionConnectedEvent event) {
        Principal user = event.getUser();
        String sessionId = SimpMessageHeaderAccessor.getSessionId(event.getMessage().getHeaders());
        if (user == null || sessionId == null) {
            return;
        }
        openSession.open(new OpenSessionCommand(playerOf(user), new SessionIdentifier(sessionId), host,
                clock.instant()));
        openSessions.incrementAndGet();
    }

    @EventListener
    public void onSubscribe(SessionSubscribeEvent event) {
        MessageHeaders headers = event.getMessage().getHeaders();
        String sessionId = SimpMessageHeaderAccessor.getSessionId(headers);
        String subscriptionId = SimpMessageHeaderAccessor.getSubscriptionId(headers);
        String destination = SimpMessageHeaderAccessor.getDestination(headers);
        Principal user = event.getUser();
        if (user == null || sessionId == null || subscriptionId == null || !SessionRules.isPresenceChannel(destination)) {
            return;
        }
        subscribeChannel.subscribe(new SubscribeChannelCommand(playerOf(user), new SessionIdentifier(sessionId),
                new SubscriptionIdentifier(subscriptionId), new SessionChannel(destination)));
    }

    @EventListener
    public void onUnsubscribe(SessionUnsubscribeEvent event) {
        MessageHeaders headers = event.getMessage().getHeaders();
        String sessionId = SimpMessageHeaderAccessor.getSessionId(headers);
        String subscriptionId = SimpMessageHeaderAccessor.getSubscriptionId(headers);
        Principal user = event.getUser();
        if (user == null || sessionId == null || subscriptionId == null) {
            return;
        }
        unsubscribeChannel.unsubscribe(new UnsubscribeChannelCommand(playerOf(user), new SessionIdentifier(sessionId),
                new SubscriptionIdentifier(subscriptionId)));
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        Principal user = event.getUser();
        if (user == null || event.getSessionId() == null) {
            return;
        }
        openSessions.updateAndGet(current -> Math.max(0, current - 1));
        PlayerIdentifier playerId = playerOf(user);
        SessionIdentifier sessionId = new SessionIdentifier(event.getSessionId());
        disconnectSession.disconnect(new DisconnectSessionCommand(playerId, sessionId, clock.instant()));
        try {
            scheduler.schedule(() -> close(playerId, sessionId),
                    SessionRules.DISCONNECT_GRACE.toMillis(), TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException stopped) {
            // Instance en arrêt : la maintenance ferme ses sessions.
        }
    }

    /** Arrêt propre : les fermetures déjà planifiées n'ont plus à attendre. */
    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
    }

    private void close(PlayerIdentifier playerId, SessionIdentifier sessionId) {
        try {
            closeSession.close(new CloseSessionCommand(playerId, sessionId, clock.instant()));
        } catch (RuntimeException error) {
            logger.warn("Session: fermeture de la session {} en échec", sessionId.value(), error);
        }
    }

    /** Le joueur d'une session STOMP : l'identifiant du jeton est celui du joueur. */
    private static PlayerIdentifier playerOf(Principal user) {
        return new PlayerIdentifier(user.getName());
    }
}
