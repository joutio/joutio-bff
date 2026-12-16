package com.joutio.bff.presence.infrastructure.in.websocket;

import com.joutio.bff.presence.domain.identifier.PresenceSessionIdentifier;
import com.joutio.bff.presence.domain.port.in.EnterRoomPresenceUseCase;
import com.joutio.bff.presence.domain.port.in.LeaveRoomPresenceUseCase;
import com.joutio.bff.presence.infrastructure.in.websocket.response.RoomPresenceProblem;
import com.joutio.bff.presence.infrastructure.in.websocket.response.RoomPresenceRefusal;
import com.joutio.bff.room.domain.port.in.CancelMatchmakingUseCase;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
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
 * Canaux de présence : la présence d'un joueur dans un salon, ou sa recherche d'adversaire, est
 * <b>observée par le serveur</b> ; l'interface ne déclare jamais qu'elle entre ou qu'elle part.
 * Le client s'abonne au canal tant que l'écran est ouvert ; aucun message n'y est publié.
 *
 * <table>
 *   <tr><th>Signal STOMP</th><th>{@code /topic/rooms/{id}/presence}</th>
 *       <th>{@code /topic/matchmaking/tickets/{id}/presence}</th></tr>
 *   <tr><td>SUBSCRIBE</td><td>session ouverte ; entrée à la première</td><td>—</td></tr>
 *   <tr><td>UNSUBSCRIBE (écran quitté)</td><td>session fermée ; sortie {@code LEFT} à la dernière</td>
 *       <td>annulation {@code PLAYER_LEFT}</td></tr>
 *   <tr><td>DISCONNECT</td><td>session fermée après la grâce ; sortie {@code OFFLINE} à la dernière
 *       ({@link PresenceSessionListener})</td><td>annulation {@code PLAYER_LEFT}</td></tr>
 * </table>
 *
 * <p>Les sessions d'un salon sont comptées par {@link EnterRoomPresenceUseCase} et {@link LeaveRoomPresenceUseCase}, pour tous les pods. Un refus d'entrée
 * (salle pleine, non invité, sujet indisponible, salle disparue) est poussé au joueur sur
 * {@code /user/queue/room-presence}, et sa session ne compte plus.</p>
 */
@Component
@PrimaryAdapter
public class PresenceChannelListener {

    private static final Logger logger = LoggerFactory.getLogger(PresenceChannelListener.class);

    static final Pattern ROOM_CHANNEL = Pattern.compile("^/topic/rooms/([^/]+)/presence$");
    static final Pattern TICKET_CHANNEL =
            Pattern.compile("^/topic/matchmaking/tickets/([^/]+)/presence$");
    static final String ERROR_QUEUE = "/queue/room-presence";
    static final String ROOM_NOT_FOUND = "urn:joutio:room:notFound";
    /** Premier délai de réessai d'une salle encore inconnue (doublé à chaque tentative, plafonné à 1 s). */
    private static final long FIRST_RETRY_MS = 150;
    private static final long MAX_RETRY_MS = 1000;

    enum Kind {
        ROOM,
        TICKET
    }

    record Channel(Kind kind, String id, String userId) {

        PlayerIdentifier player() {
            return new PlayerIdentifier(userId);
        }

        RoomIdentifier room() {
            return new RoomIdentifier(id);
        }
    }

    private final EnterRoomPresenceUseCase enterRoom;
    private final LeaveRoomPresenceUseCase leaveRoom;
    private final CancelMatchmakingUseCase cancelMatchmaking;
    private final SimpMessagingTemplate messagingTemplate;
    private final Duration notFoundGrace;
    private final ScheduledExecutorService scheduler;

    /** Canaux ouverts par session : sessionId → subscriptionId → canal. */
    private final Map<String, Map<String, Channel>> channels = new ConcurrentHashMap<>();

    public PresenceChannelListener(
            EnterRoomPresenceUseCase enterRoom,
            LeaveRoomPresenceUseCase leaveRoom,
            CancelMatchmakingUseCase cancelMatchmaking,
            SimpMessagingTemplate messagingTemplate,
            @Value("${joutio.room-presence.not-found-grace:5s}") Duration notFoundGrace) {
        this.enterRoom = enterRoom;
        this.leaveRoom = leaveRoom;
        this.cancelMatchmaking = cancelMatchmaking;
        this.messagingTemplate = messagingTemplate;
        this.notFoundGrace = notFoundGrace;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "presence-channels");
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
        Channel channel = channelOf(destination, user.getName());
        if (channel == null) {
            return;
        }
        channels.computeIfAbsent(sessionId, _ -> new ConcurrentHashMap<>())
                .put(subscriptionId, channel);
        if (channel.kind() == Kind.ROOM) {
            CompletableFuture<Void> entered = attempt(() -> enterRoom.enterRoom(
                    new PresenceSessionIdentifier(sessionId),
                    channel.player(),
                    channel.room()));
            handleEntry(entered, channel, sessionId, subscriptionId, System.currentTimeMillis(), FIRST_RETRY_MS);
        }
    }

    @EventListener
    public void onUnsubscribe(SessionUnsubscribeEvent event) {
        Message<byte[]> message = event.getMessage();
        String sessionId = SimpMessageHeaderAccessor.getSessionId(message.getHeaders());
        String subscriptionId = SimpMessageHeaderAccessor.getSubscriptionId(message.getHeaders());
        if (sessionId == null || subscriptionId == null) {
            return;
        }
        Map<String, Channel> session = channels.get(sessionId);
        if (session == null) {
            return;
        }
        Channel channel = session.remove(subscriptionId);
        if (channel == null) {
            return;
        }
        if (channel.kind() == Kind.ROOM) {
            leaveRoom.leaveRoom(new PresenceSessionIdentifier(sessionId), channel.player(), channel.room());
        } else {
            cancelTicket(channel);
        }
    }

    /** Les salons sont fermés par la session, après la grâce ; les recherches s'annulent tout de suite. */
    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        String sessionId = event.getSessionId();
        if (sessionId == null) {
            return;
        }
        Map<String, Channel> session = channels.remove(sessionId);
        if (session == null) {
            return;
        }
        for (Channel channel : session.values()) {
            if (channel.kind() == Kind.TICKET) {
                cancelTicket(channel);
            }
        }
    }

    /** Arrêt propre : les recherches s'annulent (best-effort) ; les salons sont fermés avec les sessions du pod. */
    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
        for (Map<String, Channel> session : channels.values()) {
            for (Channel channel : session.values()) {
                if (channel.kind() == Kind.TICKET) {
                    cancelTicket(channel);
                }
            }
        }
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
                             Channel channel,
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
            enterRoom.abandonRoom(new PresenceSessionIdentifier(sessionId), channel.player(), channel.room());
            logger.info("Présence salon refusée: roomId={}, userId={}, type={}",
                    channel.id(),
                    channel.userId(),
                    problem.type());
            RoomPresenceRefusal refusal = new RoomPresenceRefusal(channel.id(), problem);
            messagingTemplate.convertAndSendToUser(channel.userId(), ERROR_QUEUE, refusal);
            return null;
        });
    }

    private void scheduleRetry(Channel channel,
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
                        () -> enterRoom.retryEnterRoom(channel.player(), channel.room()));
                handleEntry(entered, channel, sessionId, subscriptionId, startedAt, nextRetryMs);
            }, retryMs, TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException stopped) {
            // Pod en arrêt : le client se réabonnera ailleurs.
        }
    }

    /** Le canal est toujours ouvert (écran du salon encore affiché, même session). */
    private boolean isOpen(String sessionId, String subscriptionId, Channel channel) {
        Map<String, Channel> session = channels.get(sessionId);
        if (session == null) {
            return false;
        }
        return channel.equals(session.get(subscriptionId));
    }

    /** Un ticket déjà purgé ou déjà apparié : rien à faire. */
    private void cancelTicket(Channel channel) {
        MatchmakingIdentifier ticketId = new MatchmakingIdentifier(channel.id());
        com.joutio.matchmaking.domain.identifier.PlayerIdentifier playerId =
                new com.joutio.matchmaking.domain.identifier.PlayerIdentifier(channel.userId());
        attempt(() -> cancelMatchmaking.cancel(ticketId, playerId, MatchmakingCancelReason.PLAYER_LEFT))
                .exceptionally(error -> {
                    logger.debug("Présence: annulation ignorée ticketId={}, userId={}: {}",
                            channel.id(),
                            channel.userId(),
                            error.getMessage());
                    return null;
                });
    }

    private static CompletableFuture<Void> attempt(Supplier<CompletableFuture<Void>> action) {
        try {
            return action.get();
        } catch (RuntimeException error) {
            return CompletableFuture.failedFuture(error);
        }
    }

    static @Nullable Channel channelOf(String destination, String userId) {
        Matcher room = ROOM_CHANNEL.matcher(destination);
        if (room.matches()) {
            return new Channel(Kind.ROOM, room.group(1), userId);
        }
        Matcher ticket = TICKET_CHANNEL.matcher(destination);
        if (ticket.matches()) {
            return new Channel(Kind.TICKET, ticket.group(1), userId);
        }
        return null;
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
}
