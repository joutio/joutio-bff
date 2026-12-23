package com.joutio.bff.screen.result;

import com.joutio.bff.screen.shared.BadgeItem;
import com.joutio.bff.screen.shared.DuelPlayerCard;
import com.joutio.bff.screen.shared.GameSeats;
import com.joutio.bff.screen.shared.MasteryItem;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.bff.screen.shared.TopicTitleText;
import com.joutio.game.domain.identifier.PlayerIdentifier;
import com.joutio.game.domain.model.BotDifficulty;
import com.joutio.game.domain.model.CancelReason;
import com.joutio.game.domain.model.PlayerProgressSnapshot;
import com.joutio.game.domain.model.RoundStatus;
import com.joutio.game.domain.model.Rules;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.GameOutcome;
import com.joutio.game.domain.query.GameParticipant;
import com.joutio.game.domain.query.GameRound;
import com.joutio.game.domain.query.RoundAnswer;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.progression.domain.model.Xp;
import com.joutio.progression.domain.query.GameReward;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * La fin d'un duel vue par l'un de ses joueurs : issue, scores et leur décompte, Elo des deux joueurs, XP gagnée et
 * maîtrise du sujet, badges débloqués, séries, et la revue des manches closes. Un entraînement contre le bot ne
 * rapporte rien : ni Elo, ni maîtrise, ni série. Tant que la progression n'a pas compté le duel, la récompense manque
 * et l'Elo est celui du départ ; le fil signale chaque part comptée ({@code GAME_REWARD}) et l'écran se relit.
 *
 * @param opponent      l'adversaire, {@code null} si son profil n'est plus servi (compte supprimé)
 * @param forfeiterId   joueur qui a abandonné, {@code null} sans abandon
 * @param botDifficulty niveau du bot d'un entraînement
 * @param tally         décompte des points du lecteur
 * @param reward        XP du duel, {@code null} pour un entraînement et tant que rien n'est compté
 * @param elo           Elo des deux joueurs, {@code null} pour un entraînement
 * @param mastery       maîtrise du sujet du lecteur, {@code null} pour un entraînement
 * @param badges        badges débloqués par le duel, dans l'ordre d'obtention, avec libellé, famille et palier
 * @param streaks       séries en cours des deux joueurs, {@code null} pour un entraînement
 * @param streakDay     la série atteinte quand ce duel ouvre un jour joué du lecteur (décidé par progression), {@code
 *                      null} s'il avait déjà joué ce jour-là, pour un entraînement et tant que rien n'est compté
 * @param rounds        les manches closes, dans l'ordre
 */
public record ResultScreen(String gameId,
                           GameOutcome outcome,
                           @Nullable String forfeiterId,
                           @Nullable CancelReason cancelReason,
                           TopicItem topic,
                           DuelPlayerCard me,
                           @Nullable DuelPlayerCard opponent,
                           @Nullable BotDifficulty botDifficulty,
                           int myScore,
                           int opponentScore,
                           Tally tally,
                           @Nullable Reward reward,
                           @Nullable Elo elo,
                           @Nullable Mastery mastery,
                           List<BadgeItem> badges,
                           @Nullable Streaks streaks,
                           @Nullable Integer streakDay,
                           List<ReviewRound> rounds) {

    /**
     * Le décompte des points du lecteur sur les manches closes.
     *
     * @param basePoints    points de base des bonnes réponses
     * @param speedBonus    points de vitesse des bonnes réponses
     * @param fastAnswers   bonnes réponses données en moins de {@value Rules#FAST_ANSWER_SECONDS} s
     * @param answeredRounds manches où le lecteur a répondu avant l'échéance
     */
    public record Tally(int basePoints, int speedBonus, int correctAnswers, int fastAnswers, int answeredRounds,
                        int totalRounds) {
    }

    /** L'XP du duel ; {@code victoryBonus} en est la part due à la victoire. */
    public record Reward(int xp, int victoryBonus) {
    }

    /**
     * L'Elo des deux joueurs après le duel (celui du départ tant qu'il n'est pas compté).
     *
     * @param ratingChange         variation de l'Elo du lecteur, nulle si le duel n'est pas classé
     * @param peakRating           meilleur Elo du lecteur
     * @param ratedGames           duels classés du lecteur
     * @param opponentRating       Elo de l'adversaire, {@code null} s'il n'est pas connu
     */
    public record Elo(int rating,
                      int ratingChange,
                      boolean rated,
                      int peakRating,
                      int ratedGames,
                      @Nullable Integer opponentRating,
                      int opponentRatingChange,
                      boolean opponentRated) {
    }

    /**
     * La maîtrise du sujet du lecteur.
     *
     * @param xp              XP cumulée dans le sujet
     * @param xpGained        XP gagnée par ce duel
     * @param nextTier        palier suivant, {@code null} au dernier
     * @param progressPercent progression vers le palier suivant (0 à 100)
     * @param remainingXp     XP qui reste avant le palier suivant
     * @param reachedTitles   titres débloqués par ce duel, un par palier atteint, dans l'ordre (décidés par progression)
     */
    public record Mastery(int xp, int xpGained, MasteryTier tier, @Nullable MasteryTier nextTier,
                          int progressPercent, int remainingXp, List<ReachedTitle> reachedTitles) {

        public Mastery {
            reachedTitles = List.copyOf(reachedTitles);
        }

        static Mastery of(Xp topicXp, Xp gained, List<ReachedTitle> reachedTitles) {
            MasteryItem mastery = MasteryItem.of(topicXp);
            return new Mastery(mastery.xp(), gained.value(), mastery.tier(), mastery.nextTier(),
                    mastery.progressPercent(), mastery.remainingXp(), reachedTitles);
        }
    }

    /**
     * Un titre que le duel débloque : son palier et le titre saisi par le sujet.
     *
     * @param title le titre saisi, dans la langue du lecteur (à défaut en français) ; {@code null} : le client compose
     *              « palier · sujet »
     */
    public record ReachedTitle(MasteryTier tier, @Nullable String title) {
    }

    /** Les séries de jours joués en cours des deux joueurs. */
    public record Streaks(int mine, int opponent) {
    }

    public static ResultScreen of(Game game, GameSeats seats, ResultParts parts) {
        GameParticipant me = seats.me();
        GameParticipant opponent = seats.opponent();
        List<GameRound> closed = game.rounds().stream()
                .filter(round -> round.status() == RoundStatus.CLOSED)
                .toList();
        DuelPlayerCard myCard = Objects.requireNonNull(parts.players().get(me.playerId().value()),
                "The reader of a result has a profile");
        ResultParts.Progress progress = parts.progress();
        return new ResultScreen(
                game.gameId().value(),
                game.outcomeFor(me.playerId()),
                valueOf(game.forfeiterId()),
                game.cancelReason(),
                parts.topic(),
                myCard,
                parts.players().get(opponent.playerId().value()),
                game.botDifficulty(),
                me.score(),
                opponent.score(),
                tallyOf(closed, me),
                progress == null ? null : rewardOf(progress.reward()),
                progress == null ? null : eloOf(progress, me, opponent),
                progress == null ? null : masteryOf(progress, parts),
                progress == null || progress.reward() == null
                        ? List.of()
                        : progress.reward().badges().stream().map(BadgeItem::of).toList(),
                progress == null ? null : new Streaks(progress.activity().currentStreak(),
                        progress.opponentActivity().currentStreak()),
                progress == null || progress.reward() == null ? null : progress.reward().streakDay(),
                closed.stream()
                        .map(round -> ReviewRound.of(round, me.participantId(), opponent.participantId(),
                                parts.language()))
                        .toList());
    }

    private static Tally tallyOf(List<GameRound> closed, GameParticipant me) {
        int basePoints = 0;
        int speedBonus = 0;
        int correct = 0;
        int fast = 0;
        int answered = 0;
        for (GameRound round : closed) {
            RoundAnswer answer = round.answers().stream()
                    .filter(candidate -> candidate.participantId() == me.participantId())
                    .findFirst()
                    .orElse(null);
            if (answer == null || answer.choice() == null) {
                continue;
            }
            answered++;
            if (answer.choice() != round.correctAnswer()) {
                continue;
            }
            int base = Rules.getBasePoints(round.round().isBonus());
            correct++;
            basePoints += base;
            speedBonus += answer.points() - base;
            if (answer.timeMs() < Rules.FAST_ANSWER_SECONDS * 1000) {
                fast++;
            }
        }
        return new Tally(basePoints, speedBonus, correct, fast, answered, Rules.TOTAL_ROUNDS);
    }

    private static @Nullable Reward rewardOf(@Nullable GameReward reward) {
        if (reward == null) {
            return null;
        }
        return new Reward(reward.xp().value(), reward.victoryBonus().value());
    }

    /** Le compte de progression fait foi ; à défaut, l'Elo du départ, recopié dans la partie. */
    private static Elo eloOf(ResultParts.Progress progress, GameParticipant me, GameParticipant opponent) {
        GameReward mine = progress.reward();
        GameReward theirs = progress.opponentReward();
        int rating = ratingOf(mine, me.progress(), progress.duel().rating().value());
        return new Elo(
                rating,
                mine == null ? 0 : mine.ratingChange().value(),
                mine != null && mine.rated(),
                Math.max(progress.duel().peakRating().value(), rating),
                progress.duel().ratedGames(),
                opponentRatingOf(theirs, opponent.progress()),
                theirs == null ? 0 : theirs.ratingChange().value(),
                theirs != null && theirs.rated());
    }

    private static int ratingOf(@Nullable GameReward reward, @Nullable PlayerProgressSnapshot start, int current) {
        if (reward != null && reward.rating() != null) {
            return reward.rating().value();
        }
        if (start != null && start.rating() != null) {
            return start.rating();
        }
        return current;
    }

    private static @Nullable Integer opponentRatingOf(@Nullable GameReward reward,
                                                      @Nullable PlayerProgressSnapshot start) {
        if (reward != null && reward.rating() != null) {
            return reward.rating().value();
        }
        if (start != null) {
            return start.rating();
        }
        return null;
    }

    private static Mastery masteryOf(ResultParts.Progress progress, ResultParts parts) {
        GameReward reward = progress.reward();
        if (reward == null) {
            return Mastery.of(progress.topicProgress().xp(), Xp.none(), List.of());
        }
        List<ReachedTitle> titles = reward.masteryTiers().stream()
                .map(tier -> new ReachedTitle(tier, TopicTitleText.of(parts.topicTitles(), tier, parts.language())))
                .toList();
        return Mastery.of(progress.topicProgress().xp(), reward.xp(), titles);
    }

    private static @Nullable String valueOf(@Nullable PlayerIdentifier playerId) {
        if (playerId == null) {
            return null;
        }
        return playerId.value();
    }
}
