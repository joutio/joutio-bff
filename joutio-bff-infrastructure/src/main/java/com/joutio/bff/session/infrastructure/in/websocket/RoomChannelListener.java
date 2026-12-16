package com.joutio.bff.session.infrastructure.in.websocket;

import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.SessionCredentials;
import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.bff.session.domain.port.in.EnterRoomUseCase;
import com.joutio.bff.session.domain.port.in.LeaveRoomUseCase;
import com.joutio.bff.session.domain.port.in.ResolveSessionPlayerUseCase;
import com.joutio.bff.session.infrastructure.in.websocket.response.RoomPresenceProblem;
import com.joutio.bff.session.infrastructure.in.websocket.response.RoomPresenceRefusal;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.microservice.core.domain.exception.BaseProblem;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import jakarta.annotation.PreDestroy;
import org.axonframework.messaging.HandlerExecutionException;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.web.socket.messaging.SessionUnsubscribeEvent;

import java.security.Principal;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Canal de présence d'une salle ({@code /topic/rooms/{id}/presence}) : la présence d'un joueur dans une salle est
 * <b>observée par le serveur</b>, l'interface ne déclare jamais qu'elle entre ou qu'elle part. Le client s'abonne au
 * canal tant que l'écran est ouvert ; aucun message n'y est publié.
 *
 * <ul>
 *   <li>{@code SUBSCRIBE} : session comptée dans la salle, entrée à la première ({@link EnterRoomUseCase}) ;</li>
 *   <li>{@code UNSUBSCRIBE} (écran quitté) : session retirée, sortie {@code LEFT} à la dernière
 *   ({@link LeaveRoomUseCase}) ;</li>
 *   <li>{@code DISCONNECT} : la session se ferme après la grâce, sortie {@code OFFLINE} à la dernière
 *   ({@link SessionListener}).</li>
 * </ul>
 *
 * <p>Un refus d'entrée (salle pleine, non invité, sujet indisponible, salle disparue) est poussé au joueur sur
 * {@code /user/queue/room-presence}, et sa session ne compte plus dans la salle.</p>
 */
@Component
@PrimaryAdapter
public class RoomChannelListener {

    private static final Logger logger = LoggerFactory.getLogger(RoomChannelListener.class);

    static final Pattern ROOM_CHANNEL = Pattern.compile("^/topic/rooms/([^/]+)/presence$");
    static final String ERROR_QUEUE = "/queue/room-presence";
    static final String ROOM_NOT_FOUND = "urn:joutio:room:notFound";
    /** Premier délai de réessai d'une salle encore inconnue (doublé à chaque tentative, plafonné à 1 s). */
    private static final long FIRST_RETRY_MS = 150;
    private static final long MAX_RETRY_MS = 1000;

    private final ResolveSessionPlayerUseCase sessionPlayers;
    private final EnterRoomUseCase enterRoom;
    private final LeaveRoomUseCase leaveRoom;
    private final SimpMessagingTemplate messagingTemplate;
    private final Duration notFoundGrace;
    private final ScheduledExecutorService scheduler;

    /** Canaux ouverts par session : sessionId → subscriptionId → canal. */
    private final Map<String, Map<String, RoomChannel>> channels = new ConcurrentHashMap<>();

    public RoomChannelListener(
            ResolveSessionPlayerUseCase sessionPlayers,
            EnterRoomUseCase enterRoom,
            LeaveRoomUseCase leaveRoom,
            SimpMessagingTemplate messagingTemplate,
            @Value("${joutio.room-presence.not-found-grace:5s}") Duration notFoundGrace) {
        this.sessionPlayers = sessionPlayers;
        this.enterRoom = enterRoom;
        this.leaveRoom = leaveRoom;
        this.messagingTemplate = messagingTemplate;
        this.notFoundGrace = notFoundGrace;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "room-channels");
            thread.setDaemon(true);
            return thread;
        });
    }

    @EventListener
    public void onSubscribe(SessionSubscribeEvent event) {
        Principal user = event.getUser();
        Message<byte[]> message = event.getMessage();
        String sessionId = SimpMessageHeaderAccessor.getSessionId(message.getHeaders());
        String subscriptionId = SimpMessageHeaderAccessor.getSubscriptionId(message.getHeaders());
        String destination = SimpMessageHeaderAccessor.getDestination(message.getHeaders());
        if (user == null || sessionId == null || subscriptionId == null || destination == null) {
            return;
        }
        RoomIdentifier roomId = roomOf(destination);
        if (roomId == null) {
            return;
        }
        SessionCredentials credentials = SessionCredentials.player(new UserIdentifier(user.getName()));
        SessionPlayer player = sessionPlayers.current(credentials);
        RoomChannel channel = new RoomChannel(roomId, player.playerId());
        channels.computeIfAbsent(sessionId, _ -> new ConcurrentHashMap<>())
                .put(subscriptionId, channel);
        CompletableFuture<Void> entered = attempt(() -> enterRoom.enterRoom(
                new SessionIdentifier(sessionId),
                channel.playerId(),
                channel.roomId()));
        handleEntry(entered, channel, sessionId, subscriptionId, System.currentTimeMillis(), FIRST_RETRY_MS);
    }

    @EventListener
    public void onUnsubscribe(SessionUnsubscribeEvent event) {
        Message<byte[]> message = event.getMessage();
        String sessionId = SimpMessageHeaderAccessor.getSessionId(message.getHeaders());
        String subscriptionId = SimpMessageHeaderAccessor.getSubscriptionId(message.getHeaders());
        if (sessionId == null || subscriptionId == null) {
            return;
        }
        Map<String, RoomChannel> session = channels.get(sessionId);
        if (session == null) {
            return;
        }
        RoomChannel channel = session.remove(subscriptionId);
        if (channel == null) {
            return;
        }
        leaveRoom.leaveRoom(new SessionIdentifier(sessionId), channel.playerId(), channel.roomId());
    }

    /** Les salles sont fermées avec la session, après la grâce ({@link SessionListener}). */
    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        String sessionId = event.getSessionId();
        if (sessionId == null) {
            return;
        }
        channels.remove(sessionId);
    }

    /** Arrêt propre : les salles sont fermées avec les sessions du pod. */
    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
        channels.clear();
    }

    int openChannels() {
        return channels.values().stream().mapToInt(Map::size).sum();
    }

    /**
     * Le client s'abonne dès la création de la salle (salle bot surtout) : sa projection peut ne pas exister encore.
     * Un {@code room:notFound} est donc réessayé, à délais croissants, pendant {@code notFoundGrace} tant que le canal
     * reste ouvert ; le refus n'est poussé au joueur qu'au-delà, et sa session ne compte plus.
     */
    private void handleEntry(CompletableFuture<Void> entered,
                             RoomChannel channel,
                             String sessionId,
                             String subscriptionId,
                             long startedAt,
                             long retryMs) {
        entered.exceptionally(error -> {
            RoomPresenceProblem problem = problemOf(error);
            boolean notFound = ROOM_NOT_FOUND.equals(problem.type());
            boolean withinGrace = System.currentTimeMillis() + retryMs - startedAt <= notFoundGrace.toMillis();
            if (notFound && withinGrace && isOpen(sessionId, subscriptionId, channel)) {
                scheduleRetry(channel, sessionId, subscriptionId, startedAt, retryMs);
                return null;
            }
            enterRoom.abandonRoom(new SessionIdentifier(sessionId), channel.playerId(), channel.roomId());
            logger.info("Présence salon refusée: roomId={}, userId={}, type={}",
                    channel.roomId().value(),
                    channel.playerId().value(),
                    problem.type());
            RoomPresenceRefusal refusal = new RoomPresenceRefusal(channel.roomId().value(), problem);
            messagingTemplate.convertAndSendToUser(channel.playerId().value(), ERROR_QUEUE, refusal);
            return null;
        });
    }

    private void scheduleRetry(RoomChannel channel,
                               String sessionId,
                               String subscriptionId,
                               long startedAt,
                               long retryMs) {
        long nextRetryMs = Math.min(retryMs * 2, MAX_RETRY_MS);
        try {
            scheduler.schedule(() -> {
                if (!isOpen(sessionId, subscriptionId, channel)) {
                    return;
                }
                CompletableFuture<Void> entered = attempt(
                        () -> enterRoom.retryEnterRoom(channel.playerId(), channel.roomId()));
                handleEntry(entered, channel, sessionId, subscriptionId, startedAt, nextRetryMs);
            }, retryMs, TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException stopped) {
            // Pod en arrêt : le client se réabonnera ailleurs.
        }
    }

    /** Le canal est toujours ouvert (écran de la salle encore affiché, même session). */
    private boolean isOpen(String sessionId, String subscriptionId, RoomChannel channel) {
        Map<String, RoomChannel> session = channels.get(sessionId);
        if (session == null) {
            return false;
        }
        return channel.equals(session.get(subscriptionId));
    }

    private static CompletableFuture<Void> attempt(Supplier<CompletableFuture<Void>> action) {
        try {
            return action.get();
        } catch (RuntimeException error) {
            return CompletableFuture.failedFuture(error);
        }
    }

    /** La salle d'un canal de présence, ou {@code null} pour une autre destination. */
    static @Nullable RoomIdentifier roomOf(String destination) {
        Matcher room = ROOM_CHANNEL.matcher(destination);
        if (!room.matches()) {
            return null;
        }
        return new RoomIdentifier(room.group(1));
    }

    /** {@code type}, {@code title}, {@code detail} d'un refus, local ou remonté par le bus. */
    static RoomPresenceProblem problemOf(Throwable error) {
        Throwable current = error;
        while (current instanceof CompletionException && current.getCause() != null) {
            current = current.getCause();
        }
        if (current instanceof BaseProblem base) {
            return new RoomPresenceProblem(base.getType(), base.getTitle(), base.getDetail());
        }
        if (current instanceof HandlerExecutionException remote
                && remote.getDetails().orElse(null) instanceof Map<?, ?> details) {
            return new RoomPresenceProblem(
                    Objects.toString(details.get("type"), null),
                    Objects.toString(details.get("title"), null),
                    Objects.toString(details.get("detail"), null));
        }
        String detail = null;
        if (current != null) {
            detail = current.getMessage();
        }
        return new RoomPresenceProblem("urn:joutio:room:presenceFailed", "Présence indisponible", detail);
    }

    /** Un canal de présence ouvert : la salle et le joueur. */
    private record RoomChannel(RoomIdentifier roomId, PlayerIdentifier playerId) {
    }
}
