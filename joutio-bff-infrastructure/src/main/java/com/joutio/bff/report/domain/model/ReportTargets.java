package com.joutio.bff.report.domain.model;

import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.List;
import java.util.Optional;

/**
 * Ce que vise un signalement, lu chez ses propriétaires : la question signalée et le créateur de son sujet (theme), le
 * joueur signalé (identity, player), la partie d'où part le signalement (game). Une cible absente est inconnue de son
 * propriétaire.
 */
public record ReportTargets(List<ReportedQuestion> questions,
                            List<ReportedPlayer> players,
                            List<PlayedGame> games) implements ValueObject {

    public ReportTargets {
        questions = List.copyOf(questions);
        players = List.copyOf(players);
        games = List.copyOf(games);
    }

    public Optional<ReportedQuestion> question(QuestionIdentifier questionId) {
        return questions.stream().filter(question -> question.questionId().equals(questionId)).findFirst();
    }

    public Optional<ReportedPlayer> player(UserIdentifier targetId) {
        return players.stream().filter(player -> player.targetId().equals(targetId)).findFirst();
    }

    public Optional<PlayedGame> game(GameIdentifier gameId) {
        return games.stream().filter(game -> game.gameId().equals(gameId)).findFirst();
    }
}
