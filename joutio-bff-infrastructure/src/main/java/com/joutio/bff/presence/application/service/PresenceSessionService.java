package com.joutio.bff.presence.application.service;

import com.joutio.bff.presence.domain.identifier.PresenceSessionIdentifier;
import com.joutio.bff.presence.domain.model.PresenceInstance;
import com.joutio.bff.presence.domain.model.PresenceRules;
import com.joutio.bff.presence.domain.model.PresenceScope;
import com.joutio.bff.presence.domain.model.PresenceSession;
import com.joutio.bff.presence.domain.port.in.ClosePresenceSessionUseCase;
import com.joutio.bff.presence.domain.port.in.EnterRoomPresenceUseCase;
import com.joutio.bff.presence.domain.port.in.LeaveRoomPresenceUseCase;
import com.joutio.bff.presence.domain.port.in.OpenPresenceSessionUseCase;
import com.joutio.bff.presence.domain.port.in.ReleaseInstanceSessionsUseCase;
import com.joutio.bff.presence.domain.port.in.RenewPresenceSessionsUseCase;
import com.joutio.bff.presence.domain.port.out.PlayerPresencePort;
import com.joutio.bff.presence.domain.port.out.PresenceSessionRepositoryPort;
import com.joutio.bff.room.domain.port.in.EnterRoomUseCase;
import com.joutio.bff.room.domain.port.in.LeaveRoomUseCase;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Présence observée sur les sessions STOMP, comptée dans {@link PresenceSessionRepositoryPort} : la première session d'un
 * joueur le met en ligne chez player, la dernière le met hors ligne ; la première session d'un joueur sur le canal
 * d'un salon le fait entrer, la dernière le fait sortir. Chaque pod renouvelle ses sessions ; celles d'un pod mort
 * expirent et le premier pod qui les balaie envoie la sortie ({@code OFFLINE}).
 */
@Service
public class PresenceSessionService implements OpenPresenceSessionUseCase,
        ClosePresenceSessionUseCase,
        EnterRoomPresenceUseCase,
        LeaveRoomPresenceUseCase,
        RenewPresenceSessionsUseCase,
        ReleaseInstanceSessionsUseCase {

    private static final Logger logger = LoggerFactory.getLogger(PresenceSessionService.class);

    private final PresenceSessionRepositoryPort store;
    private final PlayerPresencePort players;
    private final EnterRoomUseCase enterRoom;
    private final LeaveRoomUseCase leaveRoom;
    private final PresenceInstance instance;

    public PresenceSessionService(PresenceSessionRepositoryPort store,
                                  PlayerPresencePort players,
                                  EnterRoomUseCase enterRoom,
                                  LeaveRoomUseCase leaveRoom,
                                  PresenceInstance instance) {
        this.store = store;
        this.players = players;
        this.enterRoom = enterRoom;
        this.leaveRoom = leaveRoom;
        this.instance = instance;
    }

    @Override
    public PresenceInstance instance() {
        return instance;
    }

    @Override
    public void open(PresenceSessionIdentifier sessionId, PlayerIdentifier playerId) {
        PresenceSession session = new PresenceSession(sessionId, PresenceScope.connection(playerId));
        Instant now = Instant.now();
        if (store.open(session, instance, now)) {
            players.markOnline(playerId, now);
        }
    }

    @Override
    public void close(PresenceSessionIdentifier sessionId) {
        for (PresenceSession session : store.sessionsOf(sessionId)) {
            close(session, RoomLeaveReason.OFFLINE);
        }
    }

    @Override
    public CompletableFuture<Void> enterRoom(PresenceSessionIdentifier sessionId,
                                             PlayerIdentifier playerId,
                                             RoomIdentifier roomId) {
        PresenceSession session = new PresenceSession(sessionId, PresenceScope.room(playerId, roomId));
        if (!store.open(session, instance, Instant.now())) {
            return CompletableFuture.completedFuture(null);
        }
        return enter(playerId, roomId);
    }

    @Override
    public CompletableFuture<Void> retryEnterRoom(PlayerIdentifier playerId, RoomIdentifier roomId) {
        return enter(playerId, roomId);
    }

    @Override
    public void abandonRoom(PresenceSessionIdentifier sessionId, PlayerIdentifier playerId, RoomIdentifier roomId) {
        store.close(new PresenceSession(sessionId, PresenceScope.room(playerId, roomId)));
    }

    @Override
    public void leaveRoom(PresenceSessionIdentifier sessionId, PlayerIdentifier playerId, RoomIdentifier roomId) {
        close(new PresenceSession(sessionId, PresenceScope.room(playerId, roomId)), RoomLeaveReason.LEFT);
    }

    @Override
    public void renew() {
        store.renew(instance, Instant.now());
    }

    @Override
    public void sweep() {
        Instant before = Instant.now().minus(PresenceRules.SESSION_TTL);
        closeAll(store.staleSince(before));
    }

    @Override
    public void closeEarlierIncarnation(Instant startedAt) {
        closeAll(store.leftBy(instance, startedAt));
    }

    @Override
    public void closeInstance() {
        Instant after = Instant.now().plusSeconds(1);
        closeAll(store.leftBy(instance, after));
    }

    private CompletableFuture<Void> enter(PlayerIdentifier playerId, RoomIdentifier roomId) {
        return enterRoom.enter(roomId, roomPlayer(playerId));
    }

    private void closeAll(List<PresenceSession> sessions) {
        for (PresenceSession session : sessions) {
            close(session, RoomLeaveReason.OFFLINE);
        }
    }

    private void close(PresenceSession session, RoomLeaveReason reason) {
        if (!store.close(session)) {
            return;
        }
        PresenceScope scope = session.scope();
        if (scope.isConnection()) {
            players.markOffline(scope.playerId(), Instant.now());
            return;
        }
        RoomIdentifier roomId = scope.roomId();
        leaveRoom.leave(roomId, roomPlayer(scope.playerId()), reason).exceptionally(error -> {
            // Une salle déjà purgée : rien à faire.
            logger.debug("Présence: sortie ignorée roomId={}, playerId={}: {}",
                    roomId.value(),
                    scope.playerId().value(),
                    error.getMessage());
            return null;
        });
    }

    /** Le joueur tel que matchmaking le nomme dans une salle. */
    private static com.joutio.matchmaking.domain.identifier.PlayerIdentifier roomPlayer(PlayerIdentifier playerId) {
        return new com.joutio.matchmaking.domain.identifier.PlayerIdentifier(playerId.value());
    }
}
