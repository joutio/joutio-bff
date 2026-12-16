package com.joutio.bff.session.infrastructure.in.websocket;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.SessionCredentials;
import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.bff.session.domain.model.SessionRules;
import com.joutio.bff.session.domain.port.in.CloseSessionUseCase;
import com.joutio.bff.session.domain.port.in.OpenSessionUseCase;
import com.joutio.bff.session.domain.port.in.ReleaseInstanceSessionsUseCase;
import com.joutio.bff.session.domain.port.in.RenewSessionsUseCase;
import com.joutio.bff.session.domain.port.in.ResolveSessionPlayerUseCase;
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
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Le BFF est la seule surface STOMP : il traduit le cycle de vie des sessions (CONNECT/DISCONNECT) en sessions du
 * joueur ({@link OpenSessionUseCase}, {@link CloseSessionUseCase}), au nom du joueur connecté
 * ({@link ResolveSessionPlayerUseCase}). Le {@code Principal} est posé par le {@code StompAuthChannelInterceptor} du
 * SDK (nom = claim {@code user_id}).
 *
 * <p>Une session fermée ne compte plus qu'après la grâce de déconnexion ({@code joutio.room-presence.disconnect-grace},
 * 10 s) : une reconnexion pendant la grâce ouvre une nouvelle session, et le joueur ne passe ni hors ligne ni hors du
 * salon. Le pod renouvelle ses sessions et balaie celles des pods morts ; au démarrage, il ferme celles de son
 * incarnation précédente.</p>
 */
@Component
@PrimaryAdapter
public class SessionListener {

    private static final Logger logger = LoggerFactory.getLogger(SessionListener.class);

    private final ResolveSessionPlayerUseCase sessionPlayers;
    private final OpenSessionUseCase openSession;
    private final CloseSessionUseCase closeSession;
    private final RenewSessionsUseCase renewSessions;
    private final ReleaseInstanceSessionsUseCase releaseSessions;
    private final Duration disconnectGrace;
    private final Instant startedAt = Instant.now();
    private final ScheduledExecutorService scheduler;
    /** Sessions STOMP ouvertes sur ce pod (gauge {@code joutio_bff_stomp_sessions}). */
    private final AtomicLong sessions = new AtomicLong();

    public SessionListener(ResolveSessionPlayerUseCase sessionPlayers,
                           OpenSessionUseCase openSession,
                           CloseSessionUseCase closeSession,
                           RenewSessionsUseCase renewSessions,
                           ReleaseInstanceSessionsUseCase releaseSessions,
                           @Value("${joutio.room-presence.disconnect-grace:10s}") Duration disconnectGrace,
                           MeterRegistry meterRegistry) {
        this.sessionPlayers = sessionPlayers;
        this.openSession = openSession;
        this.closeSession = closeSession;
        this.renewSessions = renewSessions;
        this.releaseSessions = releaseSessions;
        this.disconnectGrace = disconnectGrace;
        Gauge.builder("joutio.bff.stomp.sessions", sessions, AtomicLong::get)
                .description("Sessions STOMP ouvertes sur ce pod")
                .register(meterRegistry);
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "player-sessions");
            thread.setDaemon(true);
            return thread;
        });
        long intervalMillis = SessionRules.RENEW_INTERVAL.toMillis();
        this.scheduler.scheduleWithFixedDelay(this::renewAndSweep, intervalMillis, intervalMillis,
                TimeUnit.MILLISECONDS);
    }

    /** Ferme les sessions laissées par une incarnation précédente de ce pod. */
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        logger.info("Session: fermeture des sessions de {} antérieures à {}",
                releaseSessions.instance().value(),
                startedAt);
        releaseSessions.closeEarlierIncarnation(startedAt);
    }

    @EventListener
    public void onSessionConnected(SessionConnectedEvent event) {
        Principal user = event.getUser();
        String sessionId = SimpMessageHeaderAccessor.getSessionId(event.getMessage().getHeaders());
        if (user == null || sessionId == null) {
            return;
        }
        sessions.incrementAndGet();
        SessionCredentials credentials = SessionCredentials.player(new UserIdentifier(user.getName()));
        SessionPlayer player = sessionPlayers.current(credentials);
        openSession.open(new SessionIdentifier(sessionId), player.playerId());
    }

    @EventListener
    public void onSessionDisconnected(SessionDisconnectEvent event) {
        String sessionId = event.getSessionId();
        if (sessionId == null) {
            return;
        }
        sessions.updateAndGet(current -> Math.max(0, current - 1));
        try {
            scheduler.schedule(() -> disconnect(sessionId), disconnectGrace.toMillis(), TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException stopped) {
            // Pod en arrêt : closeInstance ferme ses sessions.
        }
    }

    /** Arrêt propre : les sessions du pod se ferment tout de suite (best-effort ; le balayage couvre le reste). */
    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
        try {
            releaseSessions.closeInstance();
        } catch (RuntimeException error) {
            logger.debug("Session: fermeture des sessions à l'arrêt ignorée: {}", error.getMessage());
        }
    }

    private void disconnect(String sessionId) {
        try {
            closeSession.close(new SessionIdentifier(sessionId));
        } catch (RuntimeException error) {
            logger.warn("Session: fermeture de la session {} en échec", sessionId, error);
        }
    }

    private void renewAndSweep() {
        try {
            renewSessions.renew();
            renewSessions.sweep();
        } catch (RuntimeException error) {
            logger.warn("Session: renouvellement ou balayage en échec", error);
        }
    }
}
