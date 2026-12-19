package com.joutio.bff.room.application.aggregate;

import com.joutio.bff.room.domain.command.DuelistCommand.CreateBotRoomCommand;
import com.joutio.bff.room.domain.command.DuelistCommand.CreateChallengeCommand;
import com.joutio.bff.room.domain.command.DuelistCommand.CreateSharedRoomCommand;
import com.joutio.bff.room.domain.command.DuelistCommand.EnterMatchmakingCommand;
import com.joutio.bff.room.domain.model.DuelLimits;
import com.joutio.bff.room.domain.model.DuelTargets;
import com.joutio.bff.room.domain.model.OpenRoom;
import com.joutio.bff.room.domain.model.OpponentStatus;
import com.joutio.bff.room.domain.model.RematchSource;
import com.joutio.bff.room.domain.model.RoomRules;
import com.joutio.bff.room.domain.model.TopicCoverage;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.game.domain.exception.GameProblems;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ExcludedPlayers;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.exception.TopicProblems;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Un joueur qui lance un duel : défi (ou revanche), salon partagé, salle contre le bot, recherche d'adversaire. Il
 * juge chaque commande ({@code handle}) : adversaire actif, sujet jouable, aucun blocage, revanche valide, un seul défi
 * par paire et par sujet, un salon partagé par sujet, quotas du plan ; et rend la commande de matchmaking, datée de
 * l'instant de la commande. Son état est chargé pour la commande, chez leurs propriétaires : son Premium (identity),
 * les limites de duels du BFF, ses salles non terminales (matchmaking), les joueurs en relation de blocage avec lui
 * (player), son Elo ({@code null} sans progression), sa langue, et ce que vise la commande ({@link DuelTargets}). Il
 * n'est pas enregistré.
 *
 * <p>Deux créations strictement concurrentes sur des répliques différentes peuvent encore se glisser : un verrou fort
 * demanderait un agrégat de réservation dans matchmaking.</p>
 */
public final class Duelist implements AggregateRoot<Duelist, PlayerIdentifier> {

    private final PlayerIdentifier id;
    private final boolean premium;
    private final DuelLimits limits;
    private final List<OpenRoom> openRooms;
    private final Set<PlayerIdentifier> blockRelations;
    private final @Nullable Rating rating;
    private final Language language;
    private final DuelTargets targets;

    private Duelist(PlayerIdentifier id,
                    boolean premium,
                    DuelLimits limits,
                    List<OpenRoom> openRooms,
                    Set<PlayerIdentifier> blockRelations,
                    @Nullable Rating rating,
                    Language language,
                    DuelTargets targets) {
        this.id = id;
        this.premium = premium;
        this.limits = limits;
        this.openRooms = List.copyOf(openRooms);
        this.blockRelations = Set.copyOf(blockRelations);
        this.rating = rating;
        this.language = language;
        this.targets = targets;
    }

    /** Le duelliste et ce que vise sa commande, lus chez leurs propriétaires. */
    public static Duelist restore(PlayerIdentifier id,
                                  boolean premium,
                                  DuelLimits limits,
                                  List<OpenRoom> openRooms,
                                  Set<PlayerIdentifier> blockRelations,
                                  @Nullable Rating rating,
                                  Language language,
                                  DuelTargets targets) {
        return new Duelist(id, premium, limits, openRooms, blockRelations, rating, language, targets);
    }

    /**
     * Défi, ou revanche si la commande porte une partie d'origine : la salle naît {@code INVITED}. L'adversaire doit
     * être actif et avoir un profil, le sujet jouable, aucun blocage entre les deux, la revanche valide, aucun défi déjà
     * en attente entre eux sur ce sujet, et le quota de défis envoyés respecté. C'est le seul point où le blocage est
     * vérifié pour une salle nominative : un blocage ultérieur annule la salle (matchmaking).
     */
    public RoomCommand.CreateRoomCommand handle(CreateChallengeCommand command) {
        PlayerIdentifier opponentId = command.opponentId();
        requireActive(opponentId, command.at());
        targets.topic(command.topicId()).requirePlayable();
        requireNotBlockedWith(opponentId);
        GameIdentifier sourceGameId = command.sourceGameId();
        RoomOrigin origin = RoomOrigin.CHALLENGE;
        if (sourceGameId != null) {
            requireRematch(sourceGameId, opponentId);
            origin = RoomOrigin.REMATCH;
        }
        requireNoPendingChallenge(opponentId, command.topicId());
        requireChallengeQuota();
        return new RoomCommand.CreateRoomCommand(
                newRoomId(),
                command.topicId(),
                id,
                opponentId,
                origin,
                null,
                sourceGameId,
                command.at());
    }

    /** Salon partagé par lien : un seul par sujet, dans le quota du plan ; le premier qui entre devient l'adversaire. */
    public RoomCommand.CreateRoomCommand handle(CreateSharedRoomCommand command) {
        targets.topic(command.topicId()).requirePlayable();
        List<OpenRoom> shared = waitingRooms(RoomOrigin.SHARED);
        for (OpenRoom room : shared) {
            if (room.on(command.topicId())) {
                throw BffError.ROOM_ALREADY_OPEN_ON_TOPIC.problem()
                        .with("topicId", command.topicId().value())
                        .with("roomId", room.roomId().value());
            }
        }
        int limit = limits.maxOpenRooms(premium);
        if (shared.size() >= limit) {
            throw BffError.ROOM_QUOTA_EXCEEDED.problem().with("limit", limit);
        }
        return new RoomCommand.CreateRoomCommand(
                newRoomId(),
                command.topicId(),
                id,
                null,
                RoomOrigin.SHARED,
                null,
                null,
                command.at());
    }

    /**
     * Salle contre le bot, présent dès la création. Seuls les salons bot comptent dans leur quota : un salon partagé
     * ouvert sur le même sujet n'empêche jamais l'entraînement.
     */
    public RoomCommand.CreateRoomCommand handle(CreateBotRoomCommand command) {
        targets.topic(command.topicId()).requirePlayable();
        int limit = limits.maxBotRooms();
        if (waitingRooms(RoomOrigin.BOT).size() >= limit) {
            throw BffError.ROOM_QUOTA_EXCEEDED.problem().with("limit", limit);
        }
        return new RoomCommand.CreateRoomCommand(
                newRoomId(),
                command.topicId(),
                id,
                new PlayerIdentifier(JoutioConstants.SYSTEM_USER_ID),
                RoomOrigin.BOT,
                command.difficulty(),
                null,
                command.at());
    }

    /**
     * Recherche d'un adversaire sur un sujet jouable : le ticket porte l'Elo (neutre sans progression), la langue du
     * joueur, la couverture du sujet et les joueurs en relation de blocage, jamais appariés. La saga compare
     * localement, sans requête. Un sujet sans couverture connue n'est pas jouable.
     */
    public MatchmakingCommand.StartMatchmakingCommand handle(EnterMatchmakingCommand command) {
        TopicIdentifier topicId = command.topicId();
        targets.topic(topicId).requirePlayable();
        TopicLanguageCoverage coverage = targets.coverage(topicId)
                .map(TopicCoverage::coverage)
                .orElseThrow(() -> new TopicProblems.TopicUnavailableProblem(topicId.value()));
        Rating ticketRating = rating;
        if (ticketRating == null) {
            ticketRating = RoomRules.DEFAULT_RATING;
        }
        return new MatchmakingCommand.StartMatchmakingCommand(
                new MatchmakingIdentifier(UUID.randomUUID().toString()),
                id,
                topicId,
                ticketRating,
                Set.of(language),
                coverage,
                new ExcludedPlayers(blockRelations),
                command.at());
    }

    @Override
    public PlayerIdentifier getId() {
        return id;
    }

    /** L'adversaire, connu de identity et de player, ni supprimé ni suspendu à l'instant du défi. */
    private void requireActive(PlayerIdentifier opponentId, Instant at) {
        OpponentStatus opponent = targets.opponent(opponentId)
                .filter(OpponentStatus::profileFound)
                .orElseThrow(() -> BffError.PLAYER_NOT_FOUND.problem().with("playerId", opponentId.value()));
        if (opponent.deleted()) {
            throw BffError.CHALLENGE_OPPONENT_DELETED.problem().with("opponentId", opponentId.value());
        }
        if (opponent.suspendedAt(at)) {
            throw BffError.CHALLENGE_OPPONENT_SUSPENDED.problem().with("opponentId", opponentId.value());
        }
    }

    /** Blocage dans un sens ou dans l'autre : refus générique, sans dire qui a bloqué qui. */
    private void requireNotBlockedWith(PlayerIdentifier otherId) {
        if (blockRelations.contains(otherId)) {
            throw BffError.PLAYER_UNAVAILABLE.problem().with("userId", otherId.value());
        }
    }

    /**
     * Revanche : la partie d'origine existe (404 via le problème de game), le lanceur y a joué, c'est un duel entre
     * humains et l'adversaire est l'autre joueur.
     */
    private void requireRematch(GameIdentifier sourceGameId, PlayerIdentifier opponentId) {
        String gameId = sourceGameId.value();
        RematchSource source = targets.sourceGame(sourceGameId).orElseThrow(() -> new GameProblems.GameNotFoundProblem(
                new com.joutio.game.domain.identifier.GameIdentifier(gameId)));
        if (!source.seated(id)) {
            throw BffError.REMATCH_NOT_ALLOWED.problem()
                    .with("gameId", gameId)
                    .with("playerId", id.value());
        }
        if (source.againstBot()) {
            throw BffError.INVALID_REMATCH.problem("A bot duel cannot be rematched with a challenge");
        }
        if (!source.seated(opponentId)) {
            throw BffError.INVALID_REMATCH.problem("opponentId must be the other player of the source game");
        }
    }

    /** Pas de second défi en attente entre les deux mêmes joueurs sur le même sujet, dans aucun sens. */
    private void requireNoPendingChallenge(PlayerIdentifier opponentId, TopicIdentifier topicId) {
        boolean duplicate = pendingInvitations().stream()
                .anyMatch(room -> room.on(topicId) && room.opposes(id, opponentId));
        if (duplicate) {
            throw BffError.CHALLENGE_ALREADY_PENDING.problem()
                    .with("topicId", topicId.value())
                    .with("opponentId", opponentId.value());
        }
    }

    /** Seuls les défis <b>envoyés</b> en attente consomment le quota du plan. */
    private void requireChallengeQuota() {
        long sent = pendingInvitations().stream()
                .filter(room -> room.createdBy(id))
                .count();
        int limit = limits.maxPendingChallenges(premium);
        if (sent >= limit) {
            throw BffError.CHALLENGE_QUOTA_EXCEEDED.problem().with("limit", limit);
        }
    }

    private List<OpenRoom> pendingInvitations() {
        return openRooms.stream()
                .filter(OpenRoom::pendingInvitation)
                .toList();
    }

    private List<OpenRoom> waitingRooms(RoomOrigin origin) {
        return openRooms.stream()
                .filter(room -> room.waitingFrom(id, origin))
                .toList();
    }

    private static RoomIdentifier newRoomId() {
        return new RoomIdentifier(UUID.randomUUID().toString());
    }
}
