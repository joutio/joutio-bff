package com.joutio.bff.report.application.aggregate;

import com.joutio.bff.report.domain.command.ReporterCommand.ReportPlayerCommand;
import com.joutio.bff.report.domain.command.ReporterCommand.ReportQuestionCommand;
import com.joutio.bff.report.domain.model.PlayedGame;
import com.joutio.bff.report.domain.model.PlayedRound;
import com.joutio.bff.report.domain.model.ReportTargets;
import com.joutio.bff.report.domain.model.ReportedPlayer;
import com.joutio.bff.report.domain.model.ReportedQuestion;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.shared.domain.exception.BffProblem;
import com.joutio.game.domain.exception.GameProblems;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.identity.domain.command.UserReportCommand;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.model.UserReportContext;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.theme.domain.command.QuestionReportCommand;
import com.joutio.theme.domain.exception.QuestionProblems;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionReportThreadIdentifier;
import org.jmolecules.ddd.types.AggregateRoot;

import java.util.Optional;
import java.util.UUID;

/**
 * Un joueur qui signale une question ou un autre joueur. Agrégat de préparation, non enregistré : il juge chaque
 * commande ({@code handle}) — la cible existe, le signalement est permis (la partie d'où il part est terminée et il y a
 * joué, avec la question ou contre le joueur signalé) — et rédige la commande du service propriétaire (theme pour une
 * question, identity pour un joueur), datée de l'instant de la commande. Son état est chargé pour la commande : son
 * identité et ce que vise le signalement ({@link ReportTargets}).
 */
public final class Reporter implements AggregateRoot<Reporter, UserIdentifier> {

    private final UserIdentifier id;
    private final ReportTargets targets;

    private Reporter(UserIdentifier id, ReportTargets targets) {
        this.id = id;
        this.targets = targets;
    }

    /** Le joueur connecté qui signale, et ce que vise son signalement, lu chez ses propriétaires. */
    public static Reporter restore(UserIdentifier reporterId, ReportTargets targets) {
        return new Reporter(reporterId, targets);
    }

    /**
     * Signale une question : la question et la partie existent, la partie est terminée, le signalant y a participé, et
     * la question du sujet y a été jouée. Le signalement porte la question telle qu'elle a été jouée.
     */
    public QuestionReportCommand.ReportQuestionCommand handle(ReportQuestionCommand command) {
        ReportedQuestion question = targets.question(command.questionId()).orElseThrow(
                () -> new QuestionProblems.QuestionNotFoundProblem(command.questionId().value()));
        PlayedGame game = requireGame(command.gameId());
        if (!game.finished()) {
            throw questionNotAllowed("La partie n'est pas terminée", question, game);
        }
        if (!game.played(id)) {
            throw questionNotAllowed("Le joueur n'a pas participé à cette partie", question, game);
        }
        Optional<PlayedRound> round = game.round(question.questionId());
        if (round.isEmpty() || !game.on(question.topicId())) {
            throw questionNotAllowed("La question n'a pas été jouée dans cette partie", question, game);
        }
        return new QuestionReportCommand.ReportQuestionCommand(
                QuestionReportThreadIdentifier.of(question.questionId()),
                question.questionId(),
                question.topicId(),
                question.topicCreatorId(),
                new PlayerIdentifier(id.value()),
                new com.joutio.theme.domain.identifier.GameIdentifier(game.gameId().value()),
                command.reasons(),
                command.comment(),
                command.language(),
                round.get().question(),
                command.at());
    }

    /** On ne se signale pas soi-même, et le compte système est protégé. */
    private void requireReportable(UserIdentifier targetId) {
        String targetUserId = targetId.value();
        if (targetId.equals(id)) {
            throw BffError.USER_REPORT_NOT_ALLOWED.problem("Un joueur ne peut pas se signaler lui-même")
                    .with("targetUserId", targetUserId);
        }
        if (JoutioConstants.SYSTEM_USER_ID.equals(targetUserId)) {
            throw BffError.PROTECTED_ACCOUNT.problem().with("userId", targetUserId);
        }
    }

    /**
     * Signale un joueur, depuis sa fiche ou depuis une partie : le joueur est signalable, son compte existe et n'est pas
     * supprimé ; la partie éventuelle existe, est terminée et les opposait. Le signalement porte l'instantané du profil
     * visé.
     */
    public UserReportCommand.ReportUserCommand handle(ReportPlayerCommand command) {
        UserIdentifier targetId = command.targetId();
        requireReportable(targetId);
        ReportedPlayer target = targets.player(targetId)
                .orElseThrow(() -> new UserProblems.UserNotFoundProblem(targetId));
        if (target.deleted()) {
            throw BffError.USER_REPORT_TARGET_DELETED.problem().with("targetUserId", targetId.value());
        }
        UserReportContext context = UserReportContext.PROFILE;
        com.joutio.identity.domain.identifier.GameIdentifier gameId = null;
        GameIdentifier sourceGameId = command.gameId();
        if (sourceGameId != null) {
            PlayedGame played = requireGame(sourceGameId);
            requireOpponents(played, targetId);
            context = UserReportContext.GAME;
            gameId = new com.joutio.identity.domain.identifier.GameIdentifier(played.gameId().value());
        }
        return new UserReportCommand.ReportUserCommand(
                UserReportThreadIdentifier.between(targetId, id),
                new UserReportIdentifier(UUID.randomUUID().toString()),
                targetId,
                id,
                command.reasons(),
                command.comment(),
                context,
                gameId,
                target.profile(),
                command.at());
    }

    @Override
    public UserIdentifier getId() {
        return id;
    }

    private PlayedGame requireGame(GameIdentifier gameId) {
        return targets.game(gameId).orElseThrow(() -> new GameProblems.GameNotFoundProblem(gameId));
    }

    /** La partie est terminée, et le signalé y était l'adversaire du signalant. */
    private void requireOpponents(PlayedGame game, UserIdentifier targetId) {
        String targetUserId = targetId.value();
        if (!game.finished()) {
            throw BffError.USER_REPORT_NOT_ALLOWED.problem("La partie n'est pas terminée")
                    .with("targetUserId", targetUserId);
        }
        if (!game.played(id)) {
            throw BffError.USER_REPORT_NOT_ALLOWED.problem("Le joueur n'a pas participé à cette partie")
                    .with("targetUserId", targetUserId);
        }
        if (!game.played(targetId)) {
            throw BffError.USER_REPORT_NOT_ALLOWED.problem("Le joueur signalé n'est pas l'adversaire de cette partie")
                    .with("targetUserId", targetUserId);
        }
    }

    private static BffProblem questionNotAllowed(String detail, ReportedQuestion question, PlayedGame game) {
        return BffError.QUESTION_REPORT_NOT_ALLOWED.problem(detail)
                .with("questionId", question.questionId().value())
                .with("gameId", game.gameId().value());
    }
}
