package com.joutio.bff.screen.shared;

import com.joutio.game.domain.exception.GameProblems;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.game.domain.query.Game;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.joutio.bff.screen.GameFixtures.game;
import static com.joutio.bff.screen.ScreenFixtures.ME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Une partie vue par l'un de ses joueurs ; elle n'existe pas pour qui n'y joue pas. */
class GameSeatsTest {

    private static final GameIdentifier GAME = new GameIdentifier("g1");

    @Test
    void the_reader_sits_first_and_the_opponent_second() {
        Game game = game("g1", GameStatus.IN_PROGRESS);

        GameSeats seats = GameSeats.required(game, GAME, ME);

        assertThat(seats.playerIds()).containsExactly("me", "ada");
        assertThat(seats.botIds()).isEmpty();
        assertThat(seats.training()).isFalse();
    }

    @Test
    void a_game_against_the_bot_is_a_training() {
        GameSeats seats = GameSeats.required(
                game("g1", GameStatus.IN_PROGRESS, "bot", PlayerType.BOT, 0, 0, List.of()), GAME, ME);

        assertThat(seats.training()).isTrue();
        assertThat(seats.botIds()).containsExactly("bot");
    }

    @Test
    void an_unknown_game_or_one_the_reader_does_not_play_is_not_found() {
        assertThatThrownBy(() -> GameSeats.required(null, GAME, ME))
                .isInstanceOf(GameProblems.GameNotFoundProblem.class);
        assertThatThrownBy(() -> GameSeats.required(game("g1", GameStatus.IN_PROGRESS), GAME,
                new UserIdentifier("zoe")))
                .isInstanceOf(GameProblems.GameNotFoundProblem.class);
    }
}
