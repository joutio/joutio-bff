package com.joutio.bff.report;

import com.joutio.bff.report.domain.model.PlayedGame;
import com.joutio.bff.report.domain.model.ReportedPlayer;
import com.joutio.bff.report.domain.model.ReportedQuestion;
import com.joutio.bff.report.application.port.out.ReporterPort;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Faux {@link ReporterPort} : les ressources déposées par le test, rien d'autre ; garde trace des lectures. */
public final class FakeReporterPort implements ReporterPort {

    public final Map<QuestionIdentifier, ReportedQuestion> questions = new HashMap<>();
    public final Map<UserIdentifier, ReportedPlayer> players = new HashMap<>();
    public final Map<GameIdentifier, PlayedGame> games = new HashMap<>();
    public final List<Object> reads = new ArrayList<>();

    @Override
    public CompletableFuture<Optional<ReportedQuestion>> question(QuestionIdentifier questionId) {
        reads.add(questionId);
        return CompletableFuture.completedFuture(Optional.ofNullable(questions.get(questionId)));
    }

    @Override
    public CompletableFuture<Optional<ReportedPlayer>> player(UserIdentifier targetId) {
        reads.add(targetId);
        return CompletableFuture.completedFuture(Optional.ofNullable(players.get(targetId)));
    }

    @Override
    public CompletableFuture<Optional<PlayedGame>> game(GameIdentifier gameId) {
        reads.add(gameId);
        return CompletableFuture.completedFuture(Optional.ofNullable(games.get(gameId)));
    }
}
