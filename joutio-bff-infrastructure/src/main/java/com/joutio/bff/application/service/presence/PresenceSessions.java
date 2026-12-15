package com.joutio.bff.application.service.presence;

import org.jmolecules.ddd.annotation.Service;
import com.joutio.bff.domain.port.out.PresenceSessionRepositoryPort;
import com.joutio.bff.application.service.game.RoomService;

import com.joutio.bff.domain.port.out.PresenceSessionRepositoryPort.Scope;
import com.joutio.bff.domain.port.out.PresenceSessionRepositoryPort.Session;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOfflineCommand;
import com.joutio.player.domain.command.PlayerPresenceCommand.MarkPlayerOnlineCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.axonframework.commandhandling.NoHandlerForCommandException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Présence observée sur les sessions STOMP, comptée dans {@link PresenceSessionRepositoryPort} : la première session d'un
 * joueur le met en ligne chez player, la dernière le met hors ligne ; la première session d'un joueur sur le canal
 * d'un salon le fait entrer, la dernière le fait sortir. Chaque pod renouvelle ses sessions ; celles d'un pod mort
 * expirent et le premier pod qui les balaie envoie la sortie ({@code OFFLINE}).
 */
@Component
@Service
public class PresenceSessions {

    /** Cadence de renouvellement des sessions du pod. */
    public static final Duration RENEW_INTERVAL = Duration.ofSeconds(30);
    /** Une session non renouvelée depuis ce délai appartient à un pod mort. */
    public static final Duration SESSION_TTL = Duration.ofSeconds(90);

    private static final Logger logger = LoggerFactory.getLogger(PresenceSessions.class);
    private static final int MAX_ROUTING_ATTEMPTS = 30;
    private static final long ROUTING_RETRY_DELAY_SECONDS = 1;

    private final PresenceSessionRepositoryPort store;
    private final RoomService rooms;
    private final CommandGateway commandGateway;
    private final String instanceId;

    public PresenceSessions(PresenceSessionRepositoryPort store,
                            RoomService rooms,
                            CommandGateway commandGateway,
                            @Value("${spring.application.name:joutio-bff}") String applicationName,
                            @Value("${HOSTNAME:localhost}") String hostname) {
        this.store = store;
        this.rooms = rooms;
        this.commandGateway = commandGateway;
        this.instanceId = applicationName + ":" + hostname;
    }

    public String instanceId() {
        return instanceId;
    }

    /** Session STOMP connectée : le joueur passe en ligne à sa première. */
    public void connect(String sessionId, String playerId) {
        Session session = new Session(sessionId, new Scope(playerId, null));
        if (store.open(session, instanceId, Instant.now())) {
            send(MarkPlayerOnlineCommand.of(new PlayerIdentifier(playerId), Instant.now()), "online " + playerId);
        }
    }

    /** Session STOMP fermée (après la grâce) : chacune de ses portées se ferme. */
    public void disconnect(String sessionId) {
        for (Session session : store.sessionsOf(sessionId)) {
            close(session, RoomLeaveReason.OFFLINE);
        }
    }

    /** Canal du salon ouvert : le joueur entre à sa première session. */
    public CompletableFuture<Void> enterRoom(String sessionId, String playerId, String roomId) {
        Session session = new Session(sessionId, new Scope(playerId, roomId));
        if (!store.open(session, instanceId, Instant.now())) {
            return CompletableFuture.completedFuture(null);
        }
        return rooms.enter(roomId, playerId);
    }

    /** Réessaie l'entrée d'une session déjà comptée (salle pas encore projetée). */
    public CompletableFuture<Void> retryEnterRoom(String playerId, String roomId) {
        return rooms.enter(roomId, playerId);
    }

    /** Entrée refusée : la session ne compte plus, sans sortie à envoyer. */
    public void abandonRoom(String sessionId, String playerId, String roomId) {
        store.close(new Session(sessionId, new Scope(playerId, roomId)));
    }

    /** Canal du salon fermé (écran quitté) : le joueur sort à sa dernière session. */
    public void leaveRoom(String sessionId, String playerId, String roomId) {
        close(new Session(sessionId, new Scope(playerId, roomId)), RoomLeaveReason.LEFT);
    }

    /** Renouvelle les sessions du pod. */
    public void renew() {
        store.renew(instanceId, Instant.now());
    }

    /** Ferme les sessions des pods morts. */
    public void sweep() {
        Instant before = Instant.now().minus(SESSION_TTL);
        closeAll(store.staleSince(before));
    }

    /** Ferme les sessions laissées par une incarnation du pod antérieure à {@code startedAt}. */
    public void closeEarlierIncarnation(Instant startedAt) {
        closeAll(store.leftBy(instanceId, startedAt));
    }

    /** Arrêt propre du pod : toutes ses sessions se ferment tout de suite. */
    public void closeInstance() {
        Instant after = Instant.now().plusSeconds(1);
        closeAll(store.leftBy(instanceId, after));
    }

    private void closeAll(List<Session> sessions) {
        for (Session session : sessions) {
            close(session, RoomLeaveReason.OFFLINE);
        }
    }

    private void close(Session session, RoomLeaveReason reason) {
        if (!store.close(session)) {
            return;
        }
        Scope scope = session.scope();
        if (scope.roomId() == null) {
            send(MarkPlayerOfflineCommand.of(new PlayerIdentifier(scope.playerId()), Instant.now()),
                    "offline " + scope.playerId());
            return;
        }
        rooms.leave(scope.roomId(), scope.playerId(), reason).exceptionally(error -> {
            // Une salle déjà purgée : rien à faire.
            logger.debug("Présence: sortie ignorée roomId={}, playerId={}: {}",
                    scope.roomId(),
                    scope.playerId(),
                    error.getMessage());
            return null;
        });
    }

    /**
     * Au démarrage, le routage du bus distribué peut ne pas encore connaître player : la commande est retentée tant
     * que le routage n'est pas prêt, dans une fenêtre bornée.
     */
    private void send(Object command, String description) {
        sendWithRoutingRetry(command, description, 1);
    }

    private void sendWithRoutingRetry(Object command, String description, int attempt) {
        commandGateway.send(command).whenComplete((_, error) -> {
            if (error == null) {
                return;
            }
            if (!isRoutingNotReady(error)) {
                logger.warn("Présence: commande {} en échec", description, error);
                return;
            }
            if (attempt >= MAX_ROUTING_ATTEMPTS) {
                logger.warn("Présence: commande {} abandonnée après {} tentatives (routage indisponible)",
                        description,
                        attempt);
                return;
            }
            CompletableFuture.delayedExecutor(ROUTING_RETRY_DELAY_SECONDS, TimeUnit.SECONDS)
                    .execute(() -> sendWithRoutingRetry(command, description, attempt + 1));
        });
    }

    private static boolean isRoutingNotReady(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof NoHandlerForCommandException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
