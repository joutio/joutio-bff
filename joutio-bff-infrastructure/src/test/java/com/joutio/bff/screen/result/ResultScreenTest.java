package com.joutio.bff.screen.result;

import com.joutio.bff.screen.shared.DuelPlayerCard;
import com.joutio.bff.screen.shared.GameSeats;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.game.domain.model.Choice;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.game.domain.model.RoundStatus;
import com.joutio.game.domain.query.Game;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.progression.domain.event.BadgeProgressEvent;
import com.joutio.progression.domain.event.TopicProgressEvent;
import com.joutio.progression.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.identifier.TopicIdentifier;
import com.joutio.progression.domain.model.AnswerCount;
import com.joutio.progression.domain.model.DuelOutcome;
import com.joutio.progression.domain.model.DuelPerformance;
import com.joutio.progression.domain.model.GameScore;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.progression.domain.query.Activity;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.progression.domain.query.TopicProgress;
import com.joutio.theme.domain.model.TopicTierTitles;
import com.joutio.theme.domain.model.TopicTitle;
import com.joutio.theme.domain.model.TopicTitleTier;
import com.joutio.theme.domain.model.TopicTitles;
import com.joutio.theme.domain.model.TopicCategory;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static com.joutio.bff.screen.GameFixtures.FIRST;
import static com.joutio.bff.screen.GameFixtures.SECOND;
import static com.joutio.bff.screen.GameFixtures.answer;
import static com.joutio.bff.screen.GameFixtures.game;
import static com.joutio.bff.screen.GameFixtures.reward;
import static com.joutio.bff.screen.GameFixtures.round;
import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.card;
import static com.joutio.bff.screen.ScreenFixtures.profile;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Le bilan d'une partie : décompte des points sur les manches closes, Elo du compte de progression (à défaut l'Elo
 * courant) ; un entraînement ne rapporte aucune progression.
 */
class ResultScreenTest {

    private final TopicItem topic =
            TopicItem.byId(List.of(card("t1", TopicCategory.HISTORY, "Histoire", null)), Language.FR).get("t1");
    private final Map<String, DuelPlayerCard> players = Map.of(
            "me", DuelPlayerCard.bot(profile("me", "Mel", false)),
            "bot", DuelPlayerCard.bot(profile("bot", "JoutioBot", false)));

    @Test
    void the_tally_splits_base_points_and_speed_and_counts_fast_correct_answers() {
        Game training = game("g1", GameStatus.FINISHED, "bot", PlayerType.BOT, 60, 20, List.of(
                round(1, RoundStatus.CLOSED, answer(FIRST, Choice.A, 18, 1_500), answer(SECOND, Choice.A, 20, 900)),
                round(2, RoundStatus.CLOSED, answer(FIRST, Choice.B, 0, 2_000)),
                round(7, RoundStatus.CLOSED, answer(FIRST, Choice.A, 32, 5_000)),
                round(3, RoundStatus.CLOSED, answer(FIRST, null, 0, 10_000))));

        ResultScreen result = ResultScreen.of(training, GameSeats.of(training, ME).orElseThrow(),
                new ResultParts(topic, TopicTitles.NONE, players, Language.FR, null));

        assertThat(result.tally()).isEqualTo(new ResultScreen.Tally(30, 20, 2, 1, 3, 7));
        assertThat(result.myScore()).isEqualTo(60);
        assertThat(result.rounds()).hasSize(4);
    }

    @Test
    void a_training_brings_neither_reward_nor_elo_mastery_streaks_or_badges() {
        Game training = game("g1", GameStatus.FINISHED, "bot", PlayerType.BOT, 0, 0, List.of());

        ResultScreen result = ResultScreen.of(training, GameSeats.of(training, ME).orElseThrow(),
                new ResultParts(topic, TopicTitles.NONE, players, Language.FR, null));

        assertThat(result.reward()).isNull();
        assertThat(result.elo()).isNull();
        assertThat(result.mastery()).isNull();
        assertThat(result.streaks()).isNull();
        assertThat(result.badges()).isEmpty();
        assertThat(result.streakDay()).isNull();
        assertThat(result.opponent().playerId()).isEqualTo("bot");
    }

    @Test
    void the_elo_and_the_reached_tiers_come_from_the_counted_reward_and_before_it_is_counted_from_the_current_rating() {
        Game duel = game("g1", GameStatus.FINISHED, "ada", PlayerType.HUMAN, 120, 95, List.of());
        Map<String, DuelPlayerCard> humans = Map.of(
                "me", DuelPlayerCard.bot(profile("me", "Mel", false)),
                "ada", DuelPlayerCard.bot(profile("ada", "Ada", false)));
        PlayerIdentifier me = new PlayerIdentifier("me");
        Activity idle = new Activity(me, 4, 9, null, 12, List.of());
        Activity opponentIdle = new Activity(new PlayerIdentifier("ada"), 1, 3, null, 5, List.of());

        ResultScreen counted = ResultScreen.of(duel, GameSeats.of(duel, ME).orElseThrow(),
                new ResultParts(topic, IRON_TITLED, humans, Language.FR, new ResultParts.Progress(
                        reward("me", "g1", 170, 210, 10).with(dayOpened(5)).with(tierReached(MasteryTier.FER)), null, DuelProgress.initial(me),
                        TopicProgress.initial(me, new TopicIdentifier("t1")), idle, opponentIdle)));
        ResultScreen pending = ResultScreen.of(duel, GameSeats.of(duel, ME).orElseThrow(),
                new ResultParts(topic, IRON_TITLED, humans, Language.FR, new ResultParts.Progress(
                        null, null, DuelProgress.initial(me),
                        TopicProgress.initial(me, new TopicIdentifier("t1")), idle, opponentIdle)));

        assertThat(counted.elo().rating()).isEqualTo(210);
        assertThat(counted.elo().ratingChange()).isEqualTo(10);
        assertThat(counted.elo().rated()).isTrue();
        assertThat(counted.elo().peakRating()).isEqualTo(210);
        assertThat(counted.reward()).isEqualTo(new ResultScreen.Reward(170, 0));
        assertThat(counted.streaks()).isEqualTo(new ResultScreen.Streaks(4, 1));
        assertThat(counted.streakDay()).isEqualTo(5);
        assertThat(pending.elo().rating()).isEqualTo(DuelProgress.initial(me).rating().value());
        assertThat(pending.elo().rated()).isFalse();
        assertThat(pending.reward()).isNull();
        assertThat(counted.mastery().reachedTitles()).containsExactly(new ResultScreen.ReachedTitle(MasteryTier.FER, "Apprenti"));
        assertThat(pending.mastery().reachedTitles()).isEmpty();
    }

    /** Un sujet qui nomme son palier Fer en français. */
    private static final TopicTitles IRON_TITLED = new TopicTitles(Map.of(Language.FR,
            new TopicTierTitles(Map.of(TopicTitleTier.FER, new TopicTitle("Apprenti")))));

    private static TopicProgressEvent.MasteryTierReachedEvent tierReached(MasteryTier tier) {
        return new TopicProgressEvent.MasteryTierReachedEvent(new PlayerIdentifier("me"), new TopicIdentifier("t1"),
                new com.joutio.progression.domain.identifier.GameIdentifier("g1"), tier, Instant.EPOCH);
    }

    private static BadgeProgressEvent.DuelCountedEvent dayOpened(int streak) {
        return new BadgeProgressEvent.DuelCountedEvent(new PlayerIdentifier("me"),
                new com.joutio.progression.domain.identifier.GameIdentifier("g1"),
                new TopicIdentifier("t1"),
                new DuelPerformance(new GameScore(120), DuelOutcome.WIN, new AnswerCount(1), new AnswerCount(0)),
                LocalDate.of(2026, 12, 22), streak, Instant.EPOCH);
    }
}
