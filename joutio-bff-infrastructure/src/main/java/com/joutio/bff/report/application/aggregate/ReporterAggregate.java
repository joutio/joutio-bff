package com.joutio.bff.report.application.aggregate;

import com.joutio.bff.report.domain.command.ReportPlayerCommand;
import com.joutio.bff.report.domain.command.ReportQuestionCommand;
import com.joutio.bff.report.domain.model.PlayedGame;
import com.joutio.bff.report.domain.model.PlayedRound;
import com.joutio.bff.report.domain.model.ReportedPlayer;
import com.joutio.bff.report.domain.model.ReportedQuestion;
import com.joutio.bff.report.domain.model.ReporterSnapshot;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.shared.domain.exception.BffProblem;
import com.joutio.identity.domain.command.UserReportCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.model.UserReportContext;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.theme.domain.command.QuestionReportCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionReportThreadIdentifier;
import org.jmolecules.ddd.types.AggregateRoot;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Un joueur qui signale une question ou un autre joueur. Agrégat de préparation, non enregistré : il décide si le
 * signalement est permis (la partie d'où il part est terminée et il y a joué, avec la question ou contre le joueur
 * signalé) et rédige la commande du service propriétaire (theme pour une question, identity pour un joueur).
 */
public class ReporterAggregate implements AggregateRoot<ReporterAggregate, UserIdentifier> {

    private final UserIdentifier id;

    private ReporterAggregate(ReporterSnapshot snapshot) {
        this.id = snapshot.reporterId();
    }

    /** Reprend le signalant. */
    public static ReporterAggregate from(ReporterSnapshot snapshot) {
        return new ReporterAggregate(snapshot);
    }

    /**
     * Signale une question : la partie est terminée, le signalant y a participé, et la question du sujet y a été jouée.
     * Le signalement porte la question telle qu'elle a été jouée.
     */
    public QuestionReportCommand.ReportQuestionCommand reportQuestion(ReportQuestionCommand command,
                                                                      ReportedQuestion question,
                                                                      PlayedGame game,
                                                                      Instant at) {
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
                at);
    }

    /** Refus avant toute lecture : on ne se signale pas soi-même, et le compte système est protégé. */
    public void requireReportable(UserIdentifier targetId) {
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
     * Signale un joueur, depuis sa fiche ou depuis une partie ({@code game}) : le joueur est signalable et son compte
     * n'est pas supprimé ; la partie éventuelle est terminée et les opposait. Le signalement porte l'instantané du
     * profil visé.
     */
    public UserReportCommand.ReportUserCommand reportPlayer(ReportPlayerCommand command,
                                                            ReportedPlayer target,
                                                            Optional<PlayedGame> game,
                                                            Instant at) {
        UserIdentifier targetId = target.targetId();
        requireReportable(targetId);
        if (target.deleted()) {
            throw BffError.USER_REPORT_TARGET_DELETED.problem().with("targetUserId", targetId.value());
        }
        UserReportContext context = UserReportContext.PROFILE;
        com.joutio.identity.domain.identifier.GameIdentifier gameId = null;
        if (game.isPresent()) {
            PlayedGame played = game.get();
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
                at);
    }

    public ReporterSnapshot snapshot() {
        return new ReporterSnapshot(id);
    }

    @Override
    public UserIdentifier getId() {
        return id;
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
