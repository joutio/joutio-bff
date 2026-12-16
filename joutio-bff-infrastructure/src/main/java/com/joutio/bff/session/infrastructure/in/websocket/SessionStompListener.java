package com.joutio.bff.session.infrastructure.in.websocket;

import com.joutio.bff.session.application.port.in.CloseSessionUseCase;
import com.joutio.bff.session.application.port.in.OpenSessionUseCase;
import com.joutio.bff.session.application.port.in.RenewSessionsUseCase;
import com.joutio.bff.session.application.port.in.ResolveSessionPlayerUseCase;
import com.joutio.bff.session.application.port.in.SubscribeChannelUseCase;
import com.joutio.bff.session.application.port.in.UnsubscribeChannelUseCase;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.identifier.SubscriptionIdentifier;
import com.joutio.bff.session.domain.model.PresenceChannel;
import com.joutio.bff.session.domain.model.SessionCredentials;
import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.bff.session.domain.model.SessionRules;
import com.joutio.identity.domain.identifier.UserIdentifier;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PreDestroy;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.web.socket.messaging.SessionUnsubscribeEvent;

import java.security.Principal;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Le cycle de vie STOMP traduit en sessions : {@code CONNECT} ouvre la session du joueur connecté, un
 * {@code SUBSCRIBE} à un canal de présence l'y abonne, un {@code UNSUBSCRIBE} l'en retire, un {@code DISCONNECT} la
 * ferme après la grâce ({@code joutio.room-presence.disconnect-grace}, 10 s : une reconnexion pendant la grâce garde la
 * présence). Le pod renouvelle ses sessions et ferme celles des pods morts ; il ferme les siennes au démarrage
 * (incarnation précédente) et à l'arrêt. Le {@code Principal} est posé par le {@code StompAuthChannelInterceptor} du
 * SDK (nom = claim {@code user_id}).
 */
@Component
@PrimaryAdapter
public class SessionStompListener {

    private static final Logger logger = LoggerFactory.getLogger(SessionStompListener.class);

    private final ResolveSessionPlayerUseCase sessionPlayers;
    private final OpenSessionUseCase openSession;
    private final CloseSessionUseCase closeSession;
    private final SubscribeChannelUseCase subscribeChannel;
    private final UnsubscribeChannelUseCase unsubscribeChannel;
    private final RenewSessionsUseCase renewSessions;
    private final Duration disconnectGrace;
    private final ScheduledExecutorService scheduler;
    /** Sessions STOMP ouvertes sur ce pod (gauge {@code joutio_bff_stomp_sessions}). */
    private final AtomicLong openSessions = new AtomicLong();

    public SessionStompListener(ResolveSessionPlayerUseCase sessionPlayers,
                                OpenSessionUseCase openSession,
                                CloseSessionUseCase closeSession,
                                SubscribeChannelUseCase subscribeChannel,
                                UnsubscribeChannelUseCase unsubscribeChannel,
                                RenewSessionsUseCase renewSessions,
                                @Value("${joutio.room-presence.disconnect-grace:10s}") Duration disconnectGrace,
                                MeterRegistry meterRegistry) {
        this.sessionPlayers = sessionPlayers;
        this.openSession = openSession;
        this.closeSession = closeSession;
        this.subscribeChannel = subscribeChannel;
        this.unsubscribeChannel = unsubscribeChannel;
        this.renewSessions = renewSessions;
        this.disconnectGrace = disconnectGrace;
        Gauge.builder("joutio.bff.stomp.sessions", openSessions, AtomicLong::get)
                .description("Sessions STOMP ouvertes sur ce pod")
                .register(meterRegistry);
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "player-sessions");
            thread.setDaemon(true);
            return thread;
        });
        long intervalMillis = SessionRules.RENEW_INTERVAL.toMillis();
        this.scheduler.scheduleWithFixedDelay(this::renew, intervalMillis, intervalMillis, TimeUnit.MILLISECONDS);
    }

    /** Ferme les sessions laissées par l'incarnation précédente de ce pod. */
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        renewSessions.closePodSessions();
    }

    @EventListener
    public void onConnected(SessionConnectedEvent event) {
        Principal user = event.getUser();
        String sessionId = SimpMessageHeaderAccessor.getSessionId(event.getMessage().getHeaders());
        if (user == null || sessionId == null) {
            return;
        }
        openSessions.incrementAndGet();
        SessionCredentials credentials = SessionCredentials.player(new UserIdentifier(user.getName()));
        SessionPlayer player = sessionPlayers.current(credentials);
        openSession.open(new SessionIdentifier(sessionId), player.playerId());
    }

    @EventListener
    public void onSubscribe(SessionSubscribeEvent event) {
        MessageHeaders headers = event.getMessage().getHeaders();
        String sessionId = SimpMessageHeaderAccessor.getSessionId(headers);
        String subscriptionId = SimpMessageHeaderAccessor.getSubscriptionId(headers);
        String destination = SimpMessageHeaderAccessor.getDestination(headers);
        if (sessionId == null || subscriptionId == null || destination == null) {
            return;
        }
        if (!PresenceChannel.isPresence(destination)) {
            return;
        }
        subscribeChannel.subscribe(
                new SessionIdentifier(sessionId),
                new SubscriptionIdentifier(subscriptionId),
                new PresenceChannel(destination));
    }

    @EventListener
    public void onUnsubscribe(SessionUnsubscribeEvent event) {
        MessageHeaders headers = event.getMessage().getHeaders();
        String sessionId = SimpMessageHeaderAccessor.getSessionId(headers);
        String subscriptionId = SimpMessageHeaderAccessor.getSubscriptionId(headers);
        if (sessionId == null || subscriptionId == null) {
            return;
        }
        unsubscribeChannel.unsubscribe(new SessionIdentifier(sessionId), new SubscriptionIdentifier(subscriptionId));
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        String sessionId = event.getSessionId();
        if (sessionId == null) {
            return;
        }
        openSessions.updateAndGet(current -> Math.max(0, current - 1));
        try {
            scheduler.schedule(() -> close(sessionId), disconnectGrace.toMillis(), TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException stopped) {
            // Pod en arrêt : ses sessions se ferment avec lui.
        }
    }

    /** Arrêt propre : les sessions du pod se ferment tout de suite (au mieux ; les autres pods ferment le reste). */
    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
        try {
            renewSessions.closePodSessions();
        } catch (RuntimeException error) {
            logger.debug("Session: fermeture des sessions à l'arrêt ignorée: {}", error.getMessage());
        }
    }

    private void close(String sessionId) {
        try {
            closeSession.close(new SessionIdentifier(sessionId));
        } catch (RuntimeException error) {
            logger.warn("Session: fermeture de la session {} en échec", sessionId, error);
        }
    }

    private void renew() {
        try {
            renewSessions.renew();
            renewSessions.closeStale();
        } catch (RuntimeException error) {
            logger.warn("Session: renouvellement en échec", error);
        }
    }
}
