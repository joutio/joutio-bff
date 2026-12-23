package com.joutio.bff.screen.duel;

import com.joutio.bff.screen.shared.AnswerView;
import com.joutio.bff.screen.shared.GameSeats;
import com.joutio.game.domain.model.Choice;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.game.domain.model.RoundStatus;
import com.joutio.game.domain.query.Game;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.joutio.bff.screen.GameFixtures.FIRST;
import static com.joutio.bff.screen.GameFixtures.SECOND;
import static com.joutio.bff.screen.GameFixtures.answer;
import static com.joutio.bff.screen.GameFixtures.game;
import static com.joutio.bff.screen.GameFixtures.round;
import static com.joutio.bff.screen.ScreenFixtures.ME;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * L'arène vue par un joueur : la question n'apparaît qu'à son affichage, la bonne réponse et le choix de l'adversaire
 * qu'à la clôture de la manche ; verdicts et scores sont connus dès chaque réponse.
 */
class DuelStateTest {

    @Test
    void a_round_not_yet_shown_hides_its_question() {
        DuelState state = stateOf(game("g1", GameStatus.IN_PROGRESS, "ada", PlayerType.HUMAN, 0, 0,
                List.of(round(1, RoundStatus.CREATED))));

        DuelRound first = state.rounds().getFirst();
        assertThat(first.round()).isEqualTo(1);
        assertThat(first.question()).isNull();
        assertThat(first.correctAnswer()).isNull();
    }

    @Test
    void before_the_round_closes_each_verdict_is_known_and_the_opponent_choice_stays_hidden() {
        DuelState state = stateOf(game("g1", GameStatus.IN_PROGRESS, "ada", PlayerType.HUMAN, 0, 0,
                List.of(round(1, RoundStatus.ANSWERABLE,
                        answer(FIRST, Choice.B, 0, 3_000), answer(SECOND, Choice.A, 20, 2_000)))));

        DuelRound first = state.rounds().getFirst();
        assertThat(first.question()).isNotNull();
        assertThat(first.question().text()).isEqualTo("Question 1");
        assertThat(first.correctAnswer()).isNull();
        assertThat(first.myAnswer()).isEqualTo(new AnswerView(Choice.B, false, 0, 3_000));
        assertThat(first.opponentAnswer()).isEqualTo(new AnswerView(null, true, 20, 2_000));
    }

    @Test
    void a_closed_round_reveals_the_correct_answer_and_both_answers() {
        DuelState state = stateOf(game("g1", GameStatus.IN_PROGRESS, "ada", PlayerType.HUMAN, 0, 0,
                List.of(round(1, RoundStatus.CLOSED,
                        answer(FIRST, Choice.B, 0, 3_000), answer(SECOND, Choice.A, 20, 2_000)))));

        DuelRound first = state.rounds().getFirst();
        assertThat(first.correctAnswer()).isEqualTo(Choice.A);
        assertThat(first.myAnswer()).isEqualTo(new AnswerView(Choice.B, false, 0, 3_000));
        assertThat(first.opponentAnswer()).isEqualTo(new AnswerView(Choice.A, true, 20, 2_000));
    }

    @Test
    void during_the_game_the_scores_count_every_answer_at_once() {
        DuelState state = stateOf(game("g1", GameStatus.IN_PROGRESS, "ada", PlayerType.HUMAN, 40, 45, List.of(
                round(1, RoundStatus.CLOSED, answer(FIRST, Choice.A, 18, 1_000), answer(SECOND, Choice.A, 20, 900)),
                round(2, RoundStatus.ANSWERABLE, answer(FIRST, Choice.A, 22, 800), answer(SECOND, Choice.A, 25, 700)))));

        assertThat(state.myScore()).isEqualTo(40);
        assertThat(state.opponentScore()).isEqualTo(45);
    }

    @Test
    void once_the_game_is_over_the_scores_are_the_final_ones() {
        DuelState state = stateOf(game("g1", GameStatus.FINISHED, "ada", PlayerType.HUMAN, 120, 95, List.of(
                round(1, RoundStatus.CLOSED, answer(FIRST, Choice.A, 18, 1_000)))));

        assertThat(state.myScore()).isEqualTo(120);
        assertThat(state.opponentScore()).isEqualTo(95);
        assertThat(state.version()).isEqualTo(7);
    }

    private static DuelState stateOf(Game game) {
        return DuelState.of(game, GameSeats.of(game, ME).orElseThrow(), Language.FR);
    }
}
