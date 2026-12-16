package com.joutio.bff.room.application.service;

import com.joutio.bff.player.domain.port.in.CheckPlayerBlockUseCase;
import com.joutio.bff.player.domain.port.out.PlayerProfilePort;
import com.joutio.bff.player.domain.port.out.ProgressionPort;
import com.joutio.bff.room.application.aggregate.DuelistAggregate;
import com.joutio.bff.room.domain.command.CreateBotRoomCommand;
import com.joutio.bff.room.domain.command.CreateChallengeCommand;
import com.joutio.bff.room.domain.command.CreateSharedRoomCommand;
import com.joutio.bff.room.domain.model.DuelistSnapshot;
import com.joutio.bff.room.domain.model.OpponentStatus;
import com.joutio.bff.room.domain.model.PlayableTopic;
import com.joutio.bff.room.domain.model.RematchSource;
import com.joutio.bff.room.domain.model.RoomRules;
import com.joutio.bff.room.domain.port.in.CreateBotRoomUseCase;
import com.joutio.bff.room.domain.port.in.CreateChallengeUseCase;
import com.joutio.bff.room.domain.port.in.CreateSharedRoomUseCase;
import com.joutio.bff.room.domain.port.in.EnterRoomUseCase;
import com.joutio.bff.room.domain.port.in.LeaveRoomUseCase;
import com.joutio.bff.room.domain.port.out.DuelistPort;
import com.joutio.bff.room.domain.port.out.MatchmakingCommandPort;
import com.joutio.bff.room.domain.port.out.RoomReadPort;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.exception.RoomProblems;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.PlayerName;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.TopicXp;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.progression.domain.query.TopicProgress;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Salles : préparation des commandes de création du catalogue ({@code create-challenge}, {@code create-room},
 * {@code create-bot-room}), entrée et départ (présence STOMP, première et dernière session du joueur dans la salle).
 * Une création lit en parallèle le duelliste et ce qu'elle vise, puis {@link DuelistAggregate} décide et rédige la
 * commande. Les données préparées sont lues chez leur propriétaire, sans cache.
 */
@Service
public class RoomPreparationService implements CreateChallengeUseCase,
        CreateSharedRoomUseCase,
        CreateBotRoomUseCase,
        EnterRoomUseCase,
        LeaveRoomUseCase {

    private final DuelistPort duelists;
    private final PlayerProfilePort players;
    private final ProgressionPort progressions;
    private final RoomReadPort roomReads;
    private final MatchmakingCommandPort matchmaking;
    private final CheckPlayerBlockUseCase blocks;

    public RoomPreparationService(DuelistPort duelists,
                                  PlayerProfilePort players,
                                  ProgressionPort progressions,
                                  RoomReadPort roomReads,
                                  MatchmakingCommandPort matchmaking,
                                  CheckPlayerBlockUseCase blocks) {
        this.duelists = duelists;
        this.players = players;
        this.progressions = progressions;
        this.roomReads = roomReads;
        this.matchmaking = matchmaking;
        this.blocks = blocks;
    }

    /** Défi ou revanche : la partie d'origine n'est lue que pour une revanche. */
    @Override
    public CompletableFuture<RoomCommand.CreateRoomCommand> challenge(CreateChallengeCommand command) {
        CompletableFuture<DuelistSnapshot> duelist = duelists.duelist(command.challengerId());
        CompletableFuture<OpponentStatus> opponent = duelists.opponent(command.opponentId());
        CompletableFuture<PlayableTopic> topic = duelists.topic(command.topicId());
        CompletableFuture<Optional<RematchSource>> rematch = rematchSource(command.sourceGameId());
        return CompletableFuture.allOf(duelist, opponent, topic, rematch).thenApply(_ ->
                DuelistAggregate.from(duelist.join()).challenge(
                        command,
                        opponent.join(),
                        topic.join(),
                        rematch.join(),
                        Instant.now()));
    }

    @Override
    public CompletableFuture<RoomCommand.CreateRoomCommand> open(CreateSharedRoomCommand command) {
        CompletableFuture<DuelistSnapshot> duelist = duelists.duelist(command.initiatorId());
        CompletableFuture<PlayableTopic> topic = duelists.topic(command.topicId());
        return duelist.thenCombine(topic, (snapshot, playable) ->
                DuelistAggregate.from(snapshot).openSharedRoom(command, playable, Instant.now()));
    }

    @Override
    public CompletableFuture<RoomCommand.CreateRoomCommand> open(CreateBotRoomCommand command) {
        CompletableFuture<DuelistSnapshot> duelist = duelists.duelist(command.initiatorId());
        CompletableFuture<PlayableTopic> topic = duelists.topic(command.topicId());
        return duelist.thenCombine(topic, (snapshot, playable) ->
                DuelistAggregate.from(snapshot).openBotRoom(command, playable, Instant.now()));
    }

    /**
     * Le joueur <b>entre</b> dans la salle (première session STOMP sur son canal de présence) : présence et, pour le
     * second humain d'un salon partagé, enregistrement comme invité. L'instantané du joueur est préparé ici, lu chez
     * ses propriétaires, et porté par la commande : la salle ne fait aucun I/O.
     */
    @Override
    public CompletableFuture<Void> enter(RoomIdentifier roomId, PlayerIdentifier playerId) {
        return room(roomId)
                .thenCompose(room -> playable(room)
                        .thenCompose(_ -> requireNotBlockedInSharedRoom(room, playerId.value()))
                        .thenCompose(_ -> snapshot(playerId.value(), room.topicId().value())))
                .thenCompose(snapshot -> matchmaking.enter(new RoomCommand.EnterRoomCommand(
                        roomId,
                        playerId,
                        snapshot,
                        Instant.now())));
    }

    /**
     * Le joueur n'est plus présent (dernière session STOMP partie). La salle est lue d'abord : une salle purgée
     * répond 404, pas une {@code AggregateDeletedException} non mappée par le SDK.
     */
    @Override
    public CompletableFuture<Void> leave(RoomIdentifier roomId, PlayerIdentifier playerId, RoomLeaveReason reason) {
        return room(roomId).thenCompose(_ -> matchmaking.leave(new RoomCommand.LeaveRoomCommand(
                roomId,
                playerId,
                reason,
                Instant.now())));
    }

    private CompletableFuture<Optional<RematchSource>> rematchSource(@Nullable GameIdentifier sourceGameId) {
        if (sourceGameId == null) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        return duelists.rematchSource(sourceGameId);
    }

    /** Une partie déjà lancée se rejoint quel que soit l'état de son sujet ; sinon, le sujet doit être jouable. */
    private CompletableFuture<Void> playable(Room room) {
        if (room.gameId() != null) {
            return CompletableFuture.completedFuture(null);
        }
        return duelists.topic(room.topicId()).thenAccept(PlayableTopic::requirePlayable);
    }

    /**
     * Salon partagé d'un joueur en relation de blocage avec son initiateur : refusé, sans dire pourquoi. Une salle
     * nominative a été vérifiée à sa création.
     */
    private CompletableFuture<Void> requireNotBlockedInSharedRoom(Room room, String playerId) {
        if (room.origin() != RoomOrigin.SHARED) {
            return CompletableFuture.completedFuture(null);
        }
        String initiatorId = RoomRules.initiatorOf(room);
        if (initiatorId == null || initiatorId.equals(playerId)) {
            return CompletableFuture.completedFuture(null);
        }
        return blocks.requireNotBlocked(
                new com.joutio.player.domain.identifier.PlayerIdentifier(playerId),
                new com.joutio.player.domain.identifier.PlayerIdentifier(initiatorId));
    }

    /**
     * Instantané du joueur qui entre, lu chez ses propriétaires. Une progression absente ne bloque pas l'entrée
     * (Elo absent et XP de sujet 0), un profil introuvable, si.
     */
    private CompletableFuture<PlayerSnapshot> snapshot(String playerId, String topicId) {
        com.joutio.progression.domain.identifier.PlayerIdentifier progressionPlayer =
                new com.joutio.progression.domain.identifier.PlayerIdentifier(playerId);
        CompletableFuture<PlayerProfile> profile = profile(playerId);
        CompletableFuture<PlayerSettings> settings =
                players.settings(new com.joutio.player.domain.identifier.PlayerIdentifier(playerId));
        CompletableFuture<@Nullable DuelProgress> progression = progressions.duelProgress(progressionPlayer)
                .exceptionally(_ -> null);
        CompletableFuture<@Nullable TopicProgress> topicProgress = progressions.topicProgress(
                        progressionPlayer,
                        new com.joutio.progression.domain.identifier.TopicIdentifier(topicId))
                .exceptionally(_ -> null);
        return CompletableFuture.allOf(profile, settings, progression, topicProgress).thenApply(_ -> {
            int xp = 0;
            TopicProgress topic = topicProgress.join();
            if (topic != null) {
                xp = Math.max(0, topic.xp().value());
            }
            return new PlayerSnapshot(
                    new PlayerName(profile.join().pseudonym().value()),
                    settings.join().language(),
                    new TopicXp(xp),
                    RoomRules.rating(progression.join()));
        });
    }

    /** Le profil du joueur qui entre ; un profil introuvable répond 404 (relais). */
    private CompletableFuture<PlayerProfile> profile(String playerId) {
        return players.profile(new com.joutio.player.domain.identifier.PlayerIdentifier(playerId))
                .thenApply(profile -> {
                    if (profile == null) {
                        throw BffError.PLAYER_NOT_FOUND.problem().with("playerId", playerId);
                    }
                    return profile;
                });
    }

    /** La salle, ou {@code RoomNotFoundProblem} : {@code GetRoomQuery} répond {@code null} hors projection. */
    private CompletableFuture<Room> room(RoomIdentifier roomId) {
        return roomReads.room(roomId).thenApply(room -> {
            if (room == null) {
                throw new RoomProblems.RoomNotFoundProblem(roomId);
            }
            return room;
        });
    }
}
