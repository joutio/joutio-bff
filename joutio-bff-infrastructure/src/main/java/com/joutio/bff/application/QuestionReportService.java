package com.joutio.bff.application;

import com.joutio.bff.application.problem.BffError;
import com.joutio.bff.application.problem.BffProblem;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.game.domain.query.GameRound;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.theme.domain.command.QuestionReportCommand;
import com.joutio.theme.domain.exception.QuestionReportProblems;
import com.joutio.theme.domain.identifier.GameIdentifier;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import com.joutio.theme.domain.identifier.QuestionReportThreadIdentifier;
import com.joutio.theme.domain.model.ImageAlt;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.QuestionAnswers;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.QuestionContent;
import com.joutio.theme.domain.model.QuestionContents;
import com.joutio.theme.domain.model.QuestionReportReason;
import com.joutio.theme.domain.model.QuestionReportReasons;
import com.joutio.theme.domain.model.QuestionReportSnapshot;
import com.joutio.theme.domain.model.QuestionText;
import com.joutio.theme.domain.model.ReportComment;
import com.joutio.theme.domain.query.Question;
import com.joutio.theme.domain.query.QuestionQuery;
import com.joutio.theme.domain.query.QuestionReport;
import com.joutio.theme.domain.query.QuestionReportQuery;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicQuery;
import com.joutio.theme.domain.exception.QuestionProblems;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Signalements de questions : préparation de {@code report-question} (le joueur a joué la question, instantané de la
 * question jouée) et emplacement d'un signalement pour le lien d'une notification.
 */
@Service
public class QuestionReportService {

    /** Corps de {@code report-question} : au moins un motif, la partie où la question a été jouée et la langue lue. */
    public record ReportQuestionRequest(@NotBlank String questionId,
                                        @NotBlank String gameId,
                                        @NotEmpty Set<QuestionReportReason> reasons,
                                        @Nullable @Size(max = ReportComment.MAX_LENGTH) String comment,
                                        @NotNull Language language) {
    }

    /**
     * Où se trouve un signalement (lien d'une notification) : son sujet et sa question. Le contenu se lit ensuite dans
     * le fil {@code question-report-thread}, réservé à l'équipe du sujet.
     */
    public record ReportDetail(String topicId, String questionId) {
    }

    private record Played(Question question, Game game, GameRound round) {
    }

    private final QueryGateway queryGateway;

    public QuestionReportService(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    /**
     * Prépare {@code report-question} : le joueur a joué cette question dans cette partie terminée ; le signalement
     * porte un instantané de la question telle qu'elle a été jouée, et le créateur du sujet.
     */
    public CompletableFuture<QuestionReportCommand.ReportQuestionCommand> report(String reporterId,
                                                                                ReportQuestionRequest request) {
        Instant reportedAt = Instant.now();
        QuestionIdentifier questionId = new QuestionIdentifier(request.questionId());
        CompletableFuture<Question> questionFuture = queryGateway.query(
                        new QuestionQuery.GetQuestionQuery(questionId),
                        QueryResponseTypes.instanceOf(Question.class))
                .thenApply(question -> {
                    if (question == null) {
                        throw new QuestionProblems.QuestionNotFoundProblem(request.questionId());
                    }
                    return question;
                });
        CompletableFuture<Game> gameFuture = queryGateway.query(
                        new GameQuery.GetGameQuery(new com.joutio.game.domain.identifier.GameIdentifier(request.gameId())),
                        QueryResponseTypes.instanceOf(Game.class))
                .thenApply(game -> GameService.found(game, request.gameId()));
        return questionFuture
                .thenCombine(gameFuture, (question, game) -> played(question, game, reporterId))
                .thenCompose(played -> queryGateway.query(
                                new TopicQuery.GetTopicQuery(played.question().topicId()),
                                QueryResponseTypes.instanceOf(Topic.class))
                        .thenApply(topic -> command(played, topic, reporterId, request, reportedAt)));
    }

    public CompletableFuture<ReportDetail> reportLocation(String reportId) {
        return queryGateway.query(
                        new QuestionReportQuery.GetQuestionReportQuery(new QuestionReportIdentifier(reportId)),
                        QueryResponseTypes.instanceOf(QuestionReport.class))
                .thenApply(report -> {
                    if (report == null) {
                        throw new QuestionReportProblems.QuestionReportNotFoundProblem(reportId);
                    }
                    return new ReportDetail(report.topicId().value(), report.questionId().value());
                });
    }

    private static QuestionReportCommand.ReportQuestionCommand command(Played played,
                                                                      @Nullable Topic topic,
                                                                      String reporterId,
                                                                      ReportQuestionRequest request,
                                                                      Instant reportedAt) {
        Question question = played.question();
        PlayerIdentifier topicCreatorId = null;
        if (topic != null) {
            topicCreatorId = topic.creatorId();
        }
        ReportComment comment = null;
        if (request.comment() != null && !request.comment().isBlank()) {
            comment = new ReportComment(request.comment());
        }
        return new QuestionReportCommand.ReportQuestionCommand(
                QuestionReportThreadIdentifier.of(question.questionId()),
                question.questionId(),
                question.topicId(),
                topicCreatorId,
                new PlayerIdentifier(reporterId),
                new GameIdentifier(played.game().gameId().value()),
                new QuestionReportReasons(request.reasons()),
                comment,
                request.language(),
                snapshot(played.round()),
                reportedAt);
    }

    /** La partie est terminée, le joueur y a participé, et la question du sujet y a été jouée. */
    private static Played played(Question question, Game game, String reporterId) {
        if (game.status() != GameStatus.FINISHED) {
            throw notAllowed("La partie n'est pas terminée", question, game);
        }
        boolean participant = game.participants()
                .stream()
                .anyMatch(candidate -> candidate.playerId().value().equals(reporterId));
        if (!participant) {
            throw notAllowed("Le joueur n'a pas participé à cette partie", question, game);
        }
        boolean sameTopic = game.topicId().value().equals(question.topicId().value());
        GameRound round = game.rounds()
                .stream()
                .filter(candidate -> candidate.questionId().value().equals(question.questionId().value()))
                .findFirst()
                .orElse(null);
        if (round == null || !sameTopic) {
            throw notAllowed("La question n'a pas été jouée dans cette partie", question, game);
        }
        return new Played(question, game, round);
    }

    private static BffProblem notAllowed(String detail, Question question, Game game) {
        return BffError.QUESTION_REPORT_NOT_ALLOWED.problem(detail)
                .with("questionId", question.questionId().value())
                .with("gameId", game.gameId().value());
    }

    /** La question telle qu'elle a été jouée : le contenu figé dans sa manche. */
    private static QuestionReportSnapshot snapshot(GameRound round) {
        Map<Language, QuestionContent> contents = new EnumMap<>(Language.class);
        round.translations().values().forEach((language, played) -> {
            Map<QuestionChoice, String> answers = new EnumMap<>(QuestionChoice.class);
            played.answers().values().forEach((choice, text) -> answers.put(QuestionChoice.valueOf(choice.name()), text));
            ImageAlt imageAlt = null;
            if (played.imageAlt() != null) {
                imageAlt = new ImageAlt(played.imageAlt().value());
            }
            QuestionContent content = new QuestionContent(
                    language,
                    new QuestionText(played.text().value()),
                    new QuestionAnswers(answers),
                    imageAlt);
            contents.put(language, content);
        });
        MediaUrl imageUrl = null;
        if (round.imageUrl() != null) {
            imageUrl = new MediaUrl(round.imageUrl().value());
        }
        QuestionChoice correctAnswer = QuestionChoice.valueOf(round.correctAnswer().name());
        return new QuestionReportSnapshot(new QuestionContents(contents), correctAnswer, imageUrl);
    }
}
