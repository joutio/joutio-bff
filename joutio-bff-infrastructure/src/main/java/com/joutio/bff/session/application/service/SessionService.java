package com.joutio.bff.session.application.service;

import com.joutio.bff.session.application.aggregate.PlayerSessionsAggregate;
import com.joutio.bff.session.domain.identifier.SessionIdentifier;
import com.joutio.bff.session.domain.model.PlayerSessionsChange;
import com.joutio.bff.session.domain.model.PlayerSessionsSnapshot;
import com.joutio.bff.session.domain.model.PresenceChange;
import com.joutio.bff.session.domain.model.PresenceSignal;
import com.joutio.bff.session.domain.model.SessionInstance;
import com.joutio.bff.session.domain.model.SessionRules;
import com.joutio.bff.session.domain.port.in.CloseSessionUseCase;
import com.joutio.bff.session.domain.port.in.EnterRoomUseCase;
import com.joutio.bff.session.domain.port.in.LeaveRoomUseCase;
import com.joutio.bff.session.domain.port.in.OpenSessionUseCase;
import com.joutio.bff.session.domain.port.in.ReleaseInstanceSessionsUseCase;
import com.joutio.bff.session.domain.port.in.RenewSessionsUseCase;
import com.joutio.bff.session.domain.port.out.PlayerPresencePort;
import com.joutio.bff.session.domain.port.out.PlayerSessionsRepositoryPort;
import com.joutio.bff.session.domain.port.out.RoomPresencePort;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/**
 * Les sessions STOMP des joueurs : chaque changement reconstruit {@link PlayerSessionsAggregate} dans la mise à jour
 * atomique du stockage, puis émet les signaux qu'il décide (player : en ligne, hors ligne ; matchmaking : entrée,
 * sortie d'une salle).
 */
@Service
public class SessionService implements OpenSessionUseCase,
        CloseSessionUseCase,
        EnterRoomUseCase,
        LeaveRoomUseCase,
        RenewSessionsUseCase,
        ReleaseInstanceSessionsUseCase {

    private static final Logger logger = LoggerFactory.getLogger(SessionService.class);

    private final PlayerSessionsRepositoryPort store;
    private final PlayerPresencePort players;
    private final RoomPresencePort rooms;
    private final SessionInstance instance;
    private final Clock clock;

    public SessionService(PlayerSessionsRepositoryPort store,
                          PlayerPresencePort players,
                          RoomPresencePort rooms,
                          SessionInstance instance,
                          Clock clock) {
        this.store = store;
        this.players = players;
        this.rooms = rooms;
        this.instance = instance;
        this.clock = clock;
    }

    @Override
    public SessionInstance instance() {
        return instance;
    }

    @Override
    public void open(SessionIdentifier sessionId, PlayerIdentifier playerId) {
        Instant now = clock.instant();
        List<PresenceSignal> signals = store.update(playerId, snapshot -> change(snapshot,
                sessions -> sessions.open(sessionId, instance, now)));
        emit(playerId, signals);
    }

    @Override
    public void close(SessionIdentifier sessionId) {
        for (PlayerIdentifier playerId : store.playersOf(sessionId)) {
            List<PresenceSignal> signals = store.update(playerId, snapshot -> change(snapshot,
                    sessions -> sessions.close(sessionId)));
            emit(playerId, signals);
        }
    }

    @Override
    public CompletableFuture<Void> enterRoom(SessionIdentifier sessionId,
                                             PlayerIdentifier playerId,
                                             RoomIdentifier roomId) {
        Instant now = clock.instant();
        List<PresenceSignal> signals = store.update(playerId, snapshot -> change(snapshot,
                sessions -> sessions.enterRoom(sessionId, roomId, instance, now)));
        boolean entered = signals.stream().anyMatch(signal -> signal.change() == PresenceChange.ROOM_ENTERED);
        if (!entered) {
            return CompletableFuture.completedFuture(null);
        }
        return rooms.enter(roomId, playerId);
    }

    @Override
    public CompletableFuture<Void> retryEnterRoom(PlayerIdentifier playerId, RoomIdentifier roomId) {
        return rooms.enter(roomId, playerId);
    }

    @Override
    public void abandonRoom(SessionIdentifier sessionId, PlayerIdentifier playerId, RoomIdentifier roomId) {
        store.update(playerId, snapshot -> change(snapshot, sessions -> {
            sessions.abandonRoom(sessionId, roomId);
            return List.of();
        }));
    }

    @Override
    public void leaveRoom(SessionIdentifier sessionId, PlayerIdentifier playerId, RoomIdentifier roomId) {
        List<PresenceSignal> signals = store.update(playerId, snapshot -> change(snapshot,
                sessions -> sessions.leaveRoom(sessionId, roomId)));
        emit(playerId, signals);
    }

    @Override
    public void renew() {
        store.renew(instance, clock.instant());
    }

    @Override
    public void sweep() {
        Instant before = clock.instant().minus(SessionRules.SESSION_TTL);
        for (PlayerIdentifier playerId : store.staleSince(before)) {
            List<PresenceSignal> signals = store.update(playerId, snapshot -> change(snapshot,
                    sessions -> sessions.closeStale(before)));
            emit(playerId, signals);
        }
    }

    @Override
    public void closeEarlierIncarnation(Instant startedAt) {
        closeLeftBy(startedAt);
    }

    @Override
    public void closeInstance() {
        Instant after = clock.instant().plusSeconds(1);
        closeLeftBy(after);
    }

    private void closeLeftBy(Instant before) {
        for (PlayerIdentifier playerId : store.leftBy(instance, before)) {
            List<PresenceSignal> signals = store.update(playerId, snapshot -> change(snapshot,
                    sessions -> sessions.closeLeftBy(instance, before)));
            emit(playerId, signals);
        }
    }

    /** Reconstruit l'agrégat, applique le comportement, rend son nouvel état et ses signaux. */
    private static PlayerSessionsChange change(PlayerSessionsSnapshot snapshot,
                                               Function<PlayerSessionsAggregate, List<PresenceSignal>> behaviour) {
        PlayerSessionsAggregate sessions = PlayerSessionsAggregate.from(snapshot);
        List<PresenceSignal> signals = behaviour.apply(sessions);
        return new PlayerSessionsChange(sessions.snapshot(), signals);
    }

    /** En ligne et hors ligne chez player, sortie de salle chez matchmaking ; l'entrée est envoyée par l'appelant. */
    private void emit(PlayerIdentifier playerId, List<PresenceSignal> signals) {
        for (PresenceSignal signal : signals) {
            switch (signal.change()) {
                case ONLINE -> players.markOnline(playerId, clock.instant());
                case OFFLINE -> players.markOffline(playerId, clock.instant());
                case ROOM_LEFT -> leave(playerId, signal);
                case ROOM_ENTERED -> {
                }
            }
        }
    }

    private void leave(PlayerIdentifier playerId, PresenceSignal signal) {
        RoomIdentifier roomId = signal.roomId();
        rooms.leave(roomId, playerId, signal.leaveReason()).exceptionally(error -> {
            // Une salle déjà purgée : rien à faire.
            logger.debug("Session: sortie ignorée roomId={}, playerId={}: {}",
                    roomId.value(),
                    playerId.value(),
                    error.getMessage());
            return null;
        });
    }
}
