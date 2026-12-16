package com.joutio.bff.session.infrastructure.in.websocket;

import com.joutio.bff.account.application.port.in.ResolveSessionPlayerUseCase;
import com.joutio.bff.account.domain.model.SessionCredentials;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.session.application.port.in.CloseSessionUseCase;
import com.joutio.bff.session.application.port.in.OpenSessionUseCase;
import com.joutio.bff.session.application.port.in.SubscribeChannelUseCase;
import com.joutio.bff.session.application.port.in.UnsubscribeChannelUseCase;
import com.joutio.bff.session.domain.command.CloseSessionCommand;
import com.joutio.bff.session.domain.command.OpenSessionCommand;
import com.joutio.bff.session.domain.command.SubscribeChannelCommand;
import com.joutio.bff.session.domain.command.UnsubscribeChannelCommand;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.MatchmakingChannel;
import com.joutio.bff.session.domain.model.RoomChannel;
import com.joutio.bff.session.domain.model.SessionChannel;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PreDestroy;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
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
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Le cycle de vie STOMP traduit en commandes de session : {@code CONNECT} ouvre la session si le compte est autorisé,
 * un {@code SUBSCRIBE} à un canal connu ouvre le canal dans le domaine au premier abonnement STOMP de la session, un
 * {@code UNSUBSCRIBE} le ferme au dernier, un {@code DISCONNECT} ferme la session après la grâce
 * ({@code joutio.room-presence.disconnect-grace}). Les identifiants d'abonnement et les destinations STOMP restent
 * dans cet adaptateur ; la maintenance des instances vit dans {@code SessionMaintenanceScheduler}.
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
    private final Duration disconnectGrace;
    private final SessionChannelCodec codec = new SessionChannelCodec();
    private final SessionChannelSubscriptions subscriptions = new SessionChannelSubscriptions();
    private final ScheduledExecutorService scheduler;
    /** Sessions STOMP ouvertes sur ce pod (gauge {@code joutio_bff_stomp_sessions}). */
    private final AtomicLong openSessions = new AtomicLong();

    public SessionStompListener(ResolveSessionPlayerUseCase sessionPlayers,
                                OpenSessionUseCase openSession,
                                CloseSessionUseCase closeSession,
                                SubscribeChannelUseCase subscribeChannel,
                                UnsubscribeChannelUseCase unsubscribeChannel,
                                @Value("${joutio.room-presence.disconnect-grace:10s}") Duration disconnectGrace,
                                MeterRegistry meterRegistry) {
        this.sessionPlayers = sessionPlayers;
        this.openSession = openSession;
        this.closeSession = closeSession;
        this.subscribeChannel = subscribeChannel;
        this.unsubscribeChannel = unsubscribeChannel;
        this.disconnectGrace = disconnectGrace;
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
        SessionCredentials credentials = SessionCredentials.player(new UserIdentifier(user.getName()));
        SessionPlayer player = sessionPlayers.current(credentials);
        if (!player.allowed()) {
            logger.warn("Session STOMP refusée: compte non autorisé userId={}", user.getName());
            return;
        }
        openSession.open(new OpenSessionCommand(player.playerId(), new SessionIdentifier(sessionId)));
        subscriptions.connected(sessionId, player.playerId());
        openSessions.incrementAndGet();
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
        Optional<SessionChannel> channel = codec.decode(destination);
        if (channel.isEmpty()) {
            return;
        }
        Principal user = event.getUser();
        if (user != null) {
            SessionCredentials credentials = SessionCredentials.player(new UserIdentifier(user.getName()));
            SessionPlayer player = sessionPlayers.current(credentials);
            if (!player.allowed()) {
                logger.warn("Session: abonnement STOMP refusé pour un compte non autorisé userId={}", user.getName());
                return;
            }
        }
        Optional<PlayerIdentifier> playerId = subscriptions.playerOf(sessionId);
        if (playerId.isEmpty()) {
            logger.debug("Session: abonnement STOMP ignoré pour une session inconnue sessionId={}", sessionId);
            return;
        }
        if (subscriptions.subscribe(sessionId, subscriptionId, channel.get())) {
            subscribeChannel.subscribe(new SubscribeChannelCommand(
                    playerId.get(),
                    new SessionIdentifier(sessionId),
                    channel.get()));
        }
    }

    @EventListener
    public void onUnsubscribe(SessionUnsubscribeEvent event) {
        MessageHeaders headers = event.getMessage().getHeaders();
        String sessionId = SimpMessageHeaderAccessor.getSessionId(headers);
        String subscriptionId = SimpMessageHeaderAccessor.getSubscriptionId(headers);
        if (sessionId == null || subscriptionId == null) {
            return;
        }
        Optional<SessionChannel> channel = subscriptions.unsubscribe(sessionId, subscriptionId);
        if (channel.isEmpty()) {
            return;
        }
        subscriptions.playerOf(sessionId).ifPresent(playerId -> unsubscribeChannel.unsubscribe(
                new UnsubscribeChannelCommand(playerId, new SessionIdentifier(sessionId), channel.get())));
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        String sessionId = event.getSessionId();
        if (sessionId == null) {
            return;
        }
        openSessions.updateAndGet(current -> Math.max(0, current - 1));
        Optional<PlayerIdentifier> playerId = subscriptions.disconnected(sessionId);
        if (playerId.isEmpty()) {
            return;
        }
        try {
            scheduler.schedule(() -> close(playerId.get(), sessionId),
                    disconnectGrace.toMillis(), TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException stopped) {
            // Pod en arrêt : la maintenance ferme ses sessions.
        }
    }

    /** Arrêt propre : les fermetures déjà planifiées n'ont plus à attendre. */
    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
    }

    private void close(PlayerIdentifier playerId, String sessionId) {
        try {
            closeSession.close(new CloseSessionCommand(playerId, new SessionIdentifier(sessionId)));
        } catch (RuntimeException error) {
            logger.warn("Session: fermeture de la session {} en échec", sessionId, error);
        }
    }

    /** Traduit une destination STOMP de présence en canal typé du domaine ; seule classe qui connaît les URLs STOMP. */
    static final class SessionChannelCodec {

        private static final Pattern ROOM = Pattern.compile("^/topic/rooms/([^/]+)/presence$");
        private static final Pattern MATCHMAKING = Pattern.compile("^/topic/matchmaking/tickets/([^/]+)/presence$");

        Optional<SessionChannel> decode(String destination) {
            if (destination == null) {
                return Optional.empty();
            }
            Matcher room = ROOM.matcher(destination);
            if (room.matches()) {
                return Optional.of(new RoomChannel(new RoomIdentifier(room.group(1))));
            }
            Matcher matchmaking = MATCHMAKING.matcher(destination);
            if (matchmaking.matches()) {
                return Optional.of(new MatchmakingChannel(new MatchmakingIdentifier(matchmaking.group(1))));
            }
            return Optional.empty();
        }
    }

    /**
     * Les abonnements STOMP d'une session par pod : associe un identifiant d'abonnement STOMP à son canal typé et compte
     * les abonnements ouverts par canal d'une même session. Le domaine ne voit que le premier abonnement d'un canal et
     * le dernier désabonnement.
     */
    static final class SessionChannelSubscriptions {

        private final Map<String, SessionState> sessions = new HashMap<>();

        synchronized void connected(String sessionId, PlayerIdentifier playerId) {
            sessions.put(sessionId, new SessionState(playerId));
        }

        synchronized Optional<PlayerIdentifier> playerOf(String sessionId) {
            SessionState state = sessions.get(sessionId);
            return state == null ? Optional.empty() : Optional.of(state.playerId());
        }

        synchronized boolean subscribe(String sessionId, String subscriptionId, SessionChannel channel) {
            SessionState state = sessions.get(sessionId);
            if (state == null) {
                return false;
            }
            SessionChannel previous = state.subscriptions().put(subscriptionId, channel);
            if (previous != null) {
                if (previous.equals(channel)) {
                    return false;
                }
                decrement(state, previous);
            }
            return increment(state, channel);
        }

        synchronized Optional<SessionChannel> unsubscribe(String sessionId, String subscriptionId) {
            SessionState state = sessions.get(sessionId);
            if (state == null) {
                return Optional.empty();
            }
            SessionChannel channel = state.subscriptions().remove(subscriptionId);
            if (channel == null) {
                return Optional.empty();
            }
            return decrement(state, channel) ? Optional.of(channel) : Optional.empty();
        }

        synchronized Optional<PlayerIdentifier> disconnected(String sessionId) {
            SessionState state = sessions.remove(sessionId);
            return state == null ? Optional.empty() : Optional.of(state.playerId());
        }

        private static boolean increment(SessionState state, SessionChannel channel) {
            int count = state.channelCounts().getOrDefault(channel, 0);
            state.channelCounts().put(channel, count + 1);
            return count == 0;
        }

        private static boolean decrement(SessionState state, SessionChannel channel) {
            int count = state.channelCounts().getOrDefault(channel, 0);
            if (count <= 1) {
                state.channelCounts().remove(channel);
                return count == 1;
            }
            state.channelCounts().put(channel, count - 1);
            return false;
        }

        private record SessionState(PlayerIdentifier playerId,
                                    Map<String, SessionChannel> subscriptions,
                                    Map<SessionChannel, Integer> channelCounts) {

            SessionState(PlayerIdentifier playerId) {
                this(playerId, new HashMap<>(), new HashMap<>());
            }
        }
    }
}
