package com.joutio.bff.report.application.port.out;

import com.joutio.bff.report.domain.model.PlayedGame;
import com.joutio.bff.report.domain.model.ReportedPlayer;
import com.joutio.bff.report.domain.model.ReportedQuestion;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Ce qu'un signalement lit chez les propriétaires : la question visée (theme), le joueur visé (identity et player), la
 * partie d'où il part (game). Vide pour une ressource inconnue.
 */
@SecondaryPort
public interface ReporterPort {

    /** La question et le créateur de son sujet. */
    CompletableFuture<Optional<ReportedQuestion>> question(QuestionIdentifier questionId);

    /** Le compte du joueur et son profil, lus en parallèle ; vide pour un compte inconnu. */
    CompletableFuture<Optional<ReportedPlayer>> player(UserIdentifier targetId);

    /** La partie ; vide tant que game ne l'a pas projetée. */
    CompletableFuture<Optional<PlayedGame>> game(GameIdentifier gameId);
}
