package com.joutio.bff.room.infrastructure.in.websocket;

import com.joutio.bff.room.domain.port.in.CancelMatchmakingUseCase;
import com.joutio.bff.session.domain.model.SessionCredentials;
import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.bff.session.domain.port.in.ResolveSessionPlayerUseCase;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import jakarta.annotation.PreDestroy;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.web.socket.messaging.SessionUnsubscribeEvent;

import java.security.Principal;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Canal de présence d'une recherche d'adversaire ({@code /topic/matchmaking/tickets/{id}/presence}) : le client s'y
 * abonne tant que l'écran de recherche est ouvert ; aucun message n'y est publié. Un {@code UNSUBSCRIBE} (écran
 * quitté) ou un {@code DISCONNECT} annule la recherche ({@code PLAYER_LEFT}), tout de suite.
 */
@Component
@PrimaryAdapter
public class MatchmakingChannelListener {

    private static final Logger logger = LoggerFactory.getLogger(MatchmakingChannelListener.class);

    static final Pattern TICKET_CHANNEL = Pattern.compile("^/topic/matchmaking/tickets/([^/]+)/presence$");

    private final ResolveSessionPlayerUseCase sessionPlayers;
    private final CancelMatchmakingUseCase cancelMatchmaking;

    /** Canaux ouverts par session : sessionId → subscriptionId → recherche. */
    private final Map<String, Map<String, TicketChannel>> channels = new ConcurrentHashMap<>();

    public MatchmakingChannelListener(ResolveSessionPlayerUseCase sessionPlayers,
                                      CancelMatchmakingUseCase cancelMatchmaking) {
        this.sessionPlayers = sessionPlayers;
        this.cancelMatchmaking = cancelMatchmaking;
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
        MatchmakingIdentifier ticketId = ticketOf(destination);
        if (ticketId == null) {
            return;
        }
        SessionCredentials credentials = SessionCredentials.player(new UserIdentifier(user.getName()));
        SessionPlayer player = sessionPlayers.current(credentials);
        TicketChannel channel = new TicketChannel(ticketId, new PlayerIdentifier(player.userId().value()));
        channels.computeIfAbsent(sessionId, _ -> new ConcurrentHashMap<>())
                .put(subscriptionId, channel);
    }

    @EventListener
    public void onUnsubscribe(SessionUnsubscribeEvent event) {
        Message<byte[]> message = event.getMessage();
        String sessionId = SimpMessageHeaderAccessor.getSessionId(message.getHeaders());
        String subscriptionId = SimpMessageHeaderAccessor.getSubscriptionId(message.getHeaders());
        if (sessionId == null || subscriptionId == null) {
            return;
        }
        Map<String, TicketChannel> session = channels.get(sessionId);
        if (session == null) {
            return;
        }
        TicketChannel channel = session.remove(subscriptionId);
        if (channel != null) {
            cancel(channel);
        }
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        String sessionId = event.getSessionId();
        if (sessionId == null) {
            return;
        }
        Map<String, TicketChannel> session = channels.remove(sessionId);
        if (session == null) {
            return;
        }
        session.values().forEach(this::cancel);
    }

    /** Arrêt propre : les recherches s'annulent (best-effort). */
    @PreDestroy
    public void shutdown() {
        for (Map<String, TicketChannel> session : channels.values()) {
            session.values().forEach(this::cancel);
        }
        channels.clear();
    }

    int openChannels() {
        return channels.values().stream().mapToInt(Map::size).sum();
    }

    /** Un ticket déjà purgé ou déjà apparié : rien à faire. */
    private void cancel(TicketChannel channel) {
        CompletableFuture<Void> cancelled;
        try {
            cancelled = cancelMatchmaking.cancel(channel.ticketId(),
                    channel.playerId(),
                    MatchmakingCancelReason.PLAYER_LEFT);
        } catch (RuntimeException error) {
            cancelled = CompletableFuture.failedFuture(error);
        }
        cancelled.exceptionally(error -> {
            logger.debug("Recherche: annulation ignorée ticketId={}, userId={}: {}",
                    channel.ticketId().value(),
                    channel.playerId().value(),
                    error.getMessage());
            return null;
        });
    }

    /** La recherche d'un canal de présence, ou {@code null} pour une autre destination. */
    static @Nullable MatchmakingIdentifier ticketOf(String destination) {
        Matcher ticket = TICKET_CHANNEL.matcher(destination);
        if (!ticket.matches()) {
            return null;
        }
        return new MatchmakingIdentifier(ticket.group(1));
    }

    /** Un canal de recherche ouvert : le ticket et son joueur. */
    private record TicketChannel(MatchmakingIdentifier ticketId, PlayerIdentifier playerId) {
    }
}
