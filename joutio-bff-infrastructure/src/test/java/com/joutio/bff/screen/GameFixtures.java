package com.joutio.bff.screen;

import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.identifier.ParticipantIdentifier;
import com.joutio.game.domain.identifier.PlayerIdentifier;
import com.joutio.game.domain.identifier.QuestionIdentifier;
import com.joutio.game.domain.identifier.RoundIdentifier;
import com.joutio.game.domain.identifier.TopicIdentifier;
import com.joutio.game.domain.model.Choice;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.game.domain.model.PlayerName;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.game.domain.model.QuestionAnswers;
import com.joutio.game.domain.model.QuestionContent;
import com.joutio.game.domain.model.QuestionContents;
import com.joutio.game.domain.model.QuestionText;
import com.joutio.game.domain.model.RoundStatus;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.GameParticipant;
import com.joutio.game.domain.query.GameRound;
import com.joutio.game.domain.query.RoundAnswer;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.progression.domain.model.EloChange;
import com.joutio.progression.domain.model.EloRating;
import com.joutio.progression.domain.model.Xp;
import com.joutio.progression.domain.query.GameReward;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

import static com.joutio.bff.screen.ScreenFixtures.NOW;

/** Parties et récompenses de test : {@code me} est toujours le premier joueur. */
public final class GameFixtures {

    public static final ParticipantIdentifier FIRST = ParticipantIdentifier.PLAYER_1;
    public static final ParticipantIdentifier SECOND = ParticipantIdentifier.PLAYER_2;

    private GameFixtures() {
    }

    /** Une partie de {@code me} contre {@code opponentId}, aux scores donnés. */
    public static Game game(String gameId, GameStatus status, String opponentId, PlayerType opponentType,
                            int myScore, int opponentScore, List<GameRound> rounds) {
        return new Game(
                new GameIdentifier(gameId),
                7,
                new TopicIdentifier("t1"),
                List.of(
                        new GameParticipant(FIRST, new PlayerIdentifier("me"), new PlayerName("Mel"),
                                PlayerType.HUMAN, null, myScore),
                        new GameParticipant(SECOND, new PlayerIdentifier(opponentId), new PlayerName("Ada"),
                                opponentType, null, opponentScore)),
                null,
                status,
                null,
                null,
                null,
                NOW,
                NOW,
                NOW,
                status == GameStatus.IN_PROGRESS ? null : NOW,
                rounds);
    }

    /** Une partie de {@code me} contre {@code ada}, sans manche. */
    public static Game game(String gameId, GameStatus status) {
        return game(gameId, status, "ada", PlayerType.HUMAN, 0, 0, List.of());
    }

    /** La manche {@code number}, en français, dont la bonne réponse est A. */
    public static GameRound round(int number, RoundStatus status, RoundAnswer... answers) {
        return new GameRound(
                RoundIdentifier.ofNumber(number),
                new QuestionIdentifier("q" + number),
                Choice.A,
                new QuestionContents(Map.of(Language.FR, new QuestionContent(
                        new QuestionText("Question " + number),
                        new QuestionAnswers(Map.of(Choice.A, "a", Choice.B, "b", Choice.C, "c", Choice.D, "d")),
                        null))),
                null,
                null,
                status,
                List.of(answers),
                status == RoundStatus.CREATED ? null : NOW,
                null,
                null,
                null,
                status == RoundStatus.CLOSED ? NOW : null,
                null);
    }

    public static RoundAnswer answer(ParticipantIdentifier participantId, @Nullable Choice choice, int points,
                                     long timeMs) {
        return new RoundAnswer(participantId, choice, points, timeMs);
    }

    /** Ce qu'une partie a rapporté à un joueur. */
    public static GameReward reward(String playerId, String gameId, int xp, int rating, int change) {
        return new GameReward(
                new com.joutio.progression.domain.identifier.GameIdentifier(gameId),
                new com.joutio.progression.domain.identifier.PlayerIdentifier(playerId),
                new Xp(xp),
                Xp.none(),
                new EloRating(rating),
                new EloChange(change),
                true,
                List.of(),
                List.of(),
                null,
                0);
    }
}
