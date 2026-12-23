package com.joutio.bff.channel;

import com.joutio.bff.screen.duel.DuelState;
import com.joutio.bff.screen.matchmaking.MatchmakingScreen;
import com.joutio.bff.screen.matchmaking.MatchmakingState;
import com.joutio.bff.screen.room.RoomState;
import com.joutio.bff.screen.shared.GameSeats;
import com.joutio.bff.shared.infrastructure.in.websocket.SessionSubscriptions;
import com.joutio.bff.shared.infrastructure.in.websocket.SharedStreams;
import com.joutio.bff.upstream.GameReads;
import com.joutio.bff.upstream.MatchmakingReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.web.socket.messaging.SessionUnsubscribeEvent;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.security.Principal;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

/**
 * Le canal de jeu, par pod, par joueur et par écran : dès qu'une session du joueur sur ce pod s'abonne au canal d'un
 * salon, d'une recherche ou d'une arène ({@link ScreenChannel}), le pod suit le record du service et pousse au joueur
 * l'état de l'écran à chaque changement ; le dernier départ ferme le suivi. Rien n'est rejoué : le client s'abonne
 * avant de lire l'écran et garde la plus haute version. Une recherche n'est poussée qu'à son joueur, une partie qu'à
 * ses deux joueurs. Un suivi qui perd ses fournisseurs se rouvre seul, à délais croissants.
 */
@Component
public class ScreenChannels {

    private static final Logger logger = LoggerFactory.getLogger(ScreenChannels.class);
    private static final Duration ENDED_RETENTION = Duration.ofMinutes(1);
    private static final Duration FIRST_REOPEN = Duration.ofSeconds(1);
    private static final Duration MAX_REOPEN = Duration.ofSeconds(30);

    private final MatchmakingReads matchmaking;
    private final GameReads games;
    private final PlayerReads players;
    private final SimpMessageSendingOperations messaging;
    private final ScheduledExecutorService scheduler;
    private final SessionSubscriptions<Key> sessions;
    private final SharedStreams<Key> channels;

    public ScreenChannels(MatchmakingReads matchmaking, GameReads games, PlayerReads players,
                          SimpMessageSendingOperations messaging) {
        this.matchmaking = matchmaking;
        this.games = games;
        this.players = players;
        this.messaging = messaging;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "screen-channels");
            thread.setDaemon(true);
            return thread;
        });
        this.sessions = new SessionSubscriptions<>(scheduler, ENDED_RETENTION);
        this.channels = new SharedStreams<>(this::open, Duration.ZERO, scheduler);
    }

    @EventListener
    public void onSubscribe(SessionSubscribeEvent event) {
        MessageHeaders headers = event.getMessage().getHeaders();
        String sessionId = SimpMessageHeaderAccessor.getSessionId(headers);
        String subscriptionId = SimpMessageHeaderAccessor.getSubscriptionId(headers);
        String destination = SimpMessageHeaderAccessor.getDestination(headers);
        Principal user = event.getUser();
        if (user == null || sessionId == null || subscriptionId == null || destination == null) {
            return;
        }
        Optional<ScreenChannel> channel = ScreenChannel.of(destination);
        if (channel.isEmpty()) {
            return;
        }
        Key key = new Key(new UserIdentifier(user.getName()), channel.get());
        if (sessions.subscribe(sessionId, subscriptionId, key, channels::release)) {
            channels.acquire(key);
        }
    }

    @EventListener
    public void onUnsubscribe(SessionUnsubscribeEvent event) {
        MessageHeaders headers = event.getMessage().getHeaders();
        String sessionId = SimpMessageHeaderAccessor.getSessionId(headers);
        String subscriptionId = SimpMessageHeaderAccessor.getSubscriptionId(headers);
        if (sessionId != null && subscriptionId != null) {
            sessions.unsubscribe(sessionId, subscriptionId, channels::release);
        }
    }

    /** Trame {@code DISCONNECT} ou socket fermé : libère les canaux de la session. */
    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        if (event.getSessionId() != null) {
            sessions.end(event.getSessionId(), channels::release);
        }
    }

    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
        channels.closeAll();
        sessions.clear();
    }

    int openChannels() {
        return channels.open();
    }

    private Disposable open(Key key) {
        return statesOf(key)
                .retryWhen(Retry.backoff(Long.MAX_VALUE, FIRST_REOPEN)
                        .maxBackoff(MAX_REOPEN)
                        .doBeforeRetry(retry -> logger.warn("Screen channel {} lost its providers, reopening: {}",
                                key.channel().destination(), retry.failure().toString())))
                .subscribe(state -> messaging.convertAndSendToUser(key.playerId().value(),
                        key.channel().userDestination(), state));
    }

    /** Les états successifs de l'écran, vus par son joueur. */
    private Flux<?> statesOf(Key key) {
        UserIdentifier playerId = key.playerId();
        return switch (key.channel()) {
            case ScreenChannel.Room room -> matchmaking.watchRoom(room.roomId()).map(RoomState::of);
            case ScreenChannel.Matchmaking search -> matchmaking.watchMatchmaking(search.matchmakingId())
                    .filter(value -> MatchmakingScreen.shownTo(value, playerId))
                    .map(MatchmakingState::of);
            case ScreenChannel.Duel duel -> Mono.fromFuture(() -> players.settings(playerId))
                    .flatMapMany(settings -> games.watchGame(duel.gameId())
                            .flatMap(game -> Mono.justOrEmpty(GameSeats.of(game, playerId))
                                    .map(seats -> DuelState.of(game, seats, settings.language()))));
        };
    }

    /** Un joueur sur l'écran d'un canal. */
    record Key(UserIdentifier playerId, ScreenChannel channel) {
    }
}
