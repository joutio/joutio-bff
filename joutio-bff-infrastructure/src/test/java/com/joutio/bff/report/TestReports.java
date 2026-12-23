package com.joutio.bff.report;

import com.joutio.bff.report.domain.command.ReportPlayerCommand;
import com.joutio.bff.report.domain.model.PlayedGame;
import com.joutio.bff.report.domain.model.ReportedPlayer;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.UserReportReason;
import com.joutio.identity.domain.model.UserReportReasons;
import com.joutio.identity.domain.model.UserReportSnapshot;
import org.jspecify.annotations.Nullable;

import java.util.Set;

/** Jeu de données des signalements de joueurs : un signalant, une cible, une partie terminée qui les opposait. */
public final class TestReports {

    public static final UserIdentifier REPORTER = new UserIdentifier("reporter");
    public static final UserIdentifier TARGET = new UserIdentifier("target");
    public static final GameIdentifier GAME = new GameIdentifier("game-1");
    public static final UserReportSnapshot PROFILE = new UserReportSnapshot("Cible");

    private TestReports() {
    }

    /** La partie terminée entre le signalant et la cible. */
    public static PlayedGame game() {
        return game(GameStatus.FINISHED, Set.of(REPORTER, TARGET));
    }

    public static PlayedGame game(GameStatus status, Set<UserIdentifier> participants) {
        return new PlayedGame(GAME, status, participants);
    }

    public static ReportedPlayer target(AccountStatus status) {
        return new ReportedPlayer(TARGET, status, PROFILE);
    }

    public static ReportPlayerCommand reportPlayer(UserIdentifier target, @Nullable GameIdentifier game) {
        return new ReportPlayerCommand(
                REPORTER,
                target,
                new UserReportReasons(Set.of(UserReportReason.values()[0])),
                null,
                game);
    }
}
