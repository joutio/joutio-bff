package com.joutio.bff.report;

import com.joutio.bff.report.domain.command.ReporterCommand.ReportPlayerCommand;
import com.joutio.bff.report.domain.command.ReporterCommand.ReportQuestionCommand;
import com.joutio.bff.report.domain.model.PlayedGame;
import com.joutio.bff.report.domain.model.PlayedRound;
import com.joutio.bff.report.domain.model.ReportedPlayer;
import com.joutio.bff.report.domain.model.ReportedQuestion;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.UserReportReason;
import com.joutio.identity.domain.model.UserReportReasons;
import com.joutio.identity.domain.model.UserReportSnapshot;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.QuestionAnswers;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.QuestionContent;
import com.joutio.theme.domain.model.QuestionContents;
import com.joutio.theme.domain.model.QuestionReportReason;
import com.joutio.theme.domain.model.QuestionReportReasons;
import com.joutio.theme.domain.model.QuestionReportSnapshot;
import com.joutio.theme.domain.model.QuestionText;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Jeu de données des signalements : un signalant, une cible, une partie terminée sur un sujet où la question a été jouée. */
public final class TestReports {

    public static final UserIdentifier REPORTER = new UserIdentifier("reporter");
    public static final UserIdentifier TARGET = new UserIdentifier("target");
    public static final QuestionIdentifier QUESTION = new QuestionIdentifier("question-1");
    public static final TopicIdentifier TOPIC = new TopicIdentifier("topic-1");
    public static final PlayerIdentifier TOPIC_CREATOR = new PlayerIdentifier("creator");
    public static final GameIdentifier GAME = new GameIdentifier("game-1");
    public static final QuestionReportSnapshot PLAYED = new QuestionReportSnapshot(
            QuestionContents.of(List.of(new QuestionContent(
                    Language.FR,
                    new QuestionText("Quelle est la capitale de la France ?"),
                    new QuestionAnswers(Map.of(
                            QuestionChoice.A, "Paris",
                            QuestionChoice.B, "Lyon",
                            QuestionChoice.C, "Marseille",
                            QuestionChoice.D, "Lille")),
                    null))),
            QuestionChoice.A,
            null);
    public static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    public static final UserReportSnapshot PROFILE = new UserReportSnapshot("Cible", null);

    private TestReports() {
    }

    public static ReportedQuestion question() {
        return new ReportedQuestion(QUESTION, TOPIC, TOPIC_CREATOR);
    }

    /** La partie terminée entre le signalant et la cible, sur {@link #TOPIC}, où {@link #QUESTION} a été jouée. */
    public static PlayedGame game() {
        return game(GameStatus.FINISHED, Set.of(REPORTER, TARGET), TOPIC);
    }

    public static PlayedGame game(GameStatus status, Set<UserIdentifier> participants, TopicIdentifier topic) {
        return new PlayedGame(GAME, status, participants, topic, List.of(new PlayedRound(QUESTION, PLAYED)));
    }

    public static ReportedPlayer target(AccountStatus status) {
        return new ReportedPlayer(TARGET, status, PROFILE);
    }

    public static ReportQuestionCommand reportQuestion() {
        return reportQuestion(QUESTION);
    }

    public static ReportQuestionCommand reportQuestion(QuestionIdentifier questionId) {
        return new ReportQuestionCommand(
                REPORTER,
                questionId,
                GAME,
                new QuestionReportReasons(Set.of(QuestionReportReason.values()[0])),
                null,
                Language.FR,
                NOW);
    }

    public static ReportPlayerCommand reportPlayer(UserIdentifier target, @Nullable GameIdentifier game) {
        return new ReportPlayerCommand(
                REPORTER,
                target,
                new UserReportReasons(Set.of(UserReportReason.values()[0])),
                null,
                game,
                NOW);
    }
}
