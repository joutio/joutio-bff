package com.joutio.bff.screen.result;

import com.joutio.bff.screen.shared.DuelPlayerCard;
import com.joutio.bff.screen.shared.DuelPlayers;
import com.joutio.bff.screen.shared.GameSeats;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.bff.upstream.GameReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.ProgressionReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.query.Game;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.progression.domain.query.Activity;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.progression.domain.query.GameReward;
import com.joutio.progression.domain.query.TopicProgress;
import com.joutio.theme.domain.query.TopicCard;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Lit l'écran de fin d'un duel : la partie, puis en parallèle sa carte de sujet, la langue du lecteur, les deux
 * joueurs et, pour un duel entre humains, ce que la progression en sait (récompenses des deux joueurs, bilan des duels
 * et XP du sujet du lecteur, séries des deux joueurs).
 */
@Service
public class ResultService {

    private final GameReads games;
    private final PlayerReads players;
    private final ProgressionReads progression;
    private final TopicReads topics;
    private final DuelPlayers duelPlayers;
    private final Clock clock;

    public ResultService(GameReads games, PlayerReads players, ProgressionReads progression, TopicReads topics,
                         DuelPlayers duelPlayers, Clock clock) {
        this.games = games;
        this.players = players;
        this.progression = progression;
        this.topics = topics;
        this.duelPlayers = duelPlayers;
        this.clock = clock;
    }

    /**
     * Une partie inconnue (pas encore projetée), ou que le lecteur ne joue pas, est refusée
     * ({@code urn:joutio:game:notFound}).
     */
    public CompletableFuture<ResultScreen> screen(UserIdentifier readerId, GameIdentifier gameId) {
        return games.game(gameId).thenCompose(game -> {
            GameSeats seats = GameSeats.required(game, gameId, readerId);
            return partsOf(readerId, game, seats).thenApply(parts -> ResultScreen.of(game, seats, parts));
        });
    }

    private CompletableFuture<ResultParts> partsOf(UserIdentifier readerId, Game game, GameSeats seats) {
        CompletableFuture<TopicCard> card = topics.card(game.topicId().value());
        CompletableFuture<PlayerSettings> settings = players.settings(readerId);
        CompletableFuture<Map<String, DuelPlayerCard>> cards = duelPlayers.cards(seats.playerIds(), seats.botIds());
        CompletableFuture<ResultParts.Progress> progress = seats.training()
                ? CompletableFuture.completedFuture(null)
                : progressOf(readerId, game, seats);
        return CompletableFuture.allOf(card, settings, cards, progress).thenApply(_ -> new ResultParts(
                TopicItem.of(card.join(), settings.join().language()),
                card.join().titles(),
                cards.join(),
                settings.join().language(),
                progress.join()));
    }

    private CompletableFuture<ResultParts.Progress> progressOf(UserIdentifier readerId, Game game, GameSeats seats) {
        String gameId = game.gameId().value();
        UserIdentifier opponentId = new UserIdentifier(seats.opponent().playerId().value());
        LocalDate today = LocalDate.now(clock);
        CompletableFuture<GameReward> reward = progression.gameReward(readerId.value(), gameId);
        CompletableFuture<GameReward> opponentReward = progression.gameReward(opponentId.value(), gameId);
        CompletableFuture<DuelProgress> duel = progression.duel(readerId);
        CompletableFuture<TopicProgress> topicProgress = progression.topicProgress(readerId, game.topicId().value());
        CompletableFuture<Activity> activity = progression.activity(readerId, today, today);
        CompletableFuture<Activity> opponentActivity = progression.activity(opponentId, today, today);
        return CompletableFuture.allOf(reward, opponentReward, duel, topicProgress, activity, opponentActivity)
                .thenApply(_ -> new ResultParts.Progress(reward.join(), opponentReward.join(), duel.join(),
                        topicProgress.join(), activity.join(), opponentActivity.join()));
    }
}
