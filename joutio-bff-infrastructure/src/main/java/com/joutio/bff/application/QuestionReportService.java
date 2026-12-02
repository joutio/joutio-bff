package com.joutio.bff.application;

import com.joutio.bff.application.problem.BffError;
import com.joutio.bff.application.problem.BffProblem;
import com.joutio.theme.domain.model.QuestionReportReason;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import com.joutio.bff.infrastructure.out.messaging.mapper.GameEventResponseMapper;
import com.joutio.bff.infrastructure.out.messaging.response.GameEventResponse;
import com.joutio.game.domain.event.GameEvent;
import com.joutio.game.domain.model.Game;
import com.joutio.game.domain.model.GameRound;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.theme.domain.command.QuestionReportCommand;
import com.joutio.theme.domain.model.Question;
import com.joutio.theme.domain.model.QuestionReport;
import com.joutio.theme.domain.model.QuestionReportRules;
import com.joutio.theme.domain.model.QuestionReportSnapshot;
import com.joutio.theme.domain.model.QuestionReportSnapshotSource;
import com.joutio.theme.domain.model.QuestionReportTranslation;
import com.joutio.theme.domain.model.Topic;
import com.joutio.theme.domain.query.QuestionQuery;
import com.joutio.theme.domain.query.QuestionReportQuery;
import com.joutio.theme.domain.query.TopicQuery;

import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Signalements de questions : préparation de {@code report-question} (le joueur a joué la question, instantané de la
 * question jouée) et emplacement d'un signalement pour le lien d'une notification.
 */
@Service
public class QuestionReportService {

    private final QueryGateway queryGateway;

    public QuestionReportService(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    /**
     * Corps de {@code report-question} : au moins un motif, la partie où la question a été jouée et la langue lue.
     */
    public record ReportQuestionRequest(@NotBlank String questionId, @NotBlank String gameId,
                                        @NotEmpty Set<QuestionReportReason> reasons,
                                        @Nullable @Size(max = QuestionReportRules.MAX_COMMENT_LENGTH) String comment,
                                        @Nullable Language language) {
    }

    /**
     * Prépare {@code report-question} : le joueur a joué cette question dans cette partie terminée ; le signalement
     * porte un instantané de la question telle qu'elle a été jouée, et le créateur du sujet.
     */
    public CompletableFuture<QuestionReportCommand.ReportQuestionCommand> report(String reporterId,
                                                                                  ReportQuestionRequest request) {
        String questionId = request.questionId();
        Instant reportedAt = Instant.now();
        CompletableFuture<Question> questionFuture = queryGateway.query(
                new QuestionQuery.GetQuestionByIdQuery(questionId), QueryResponseTypes.instanceOf(Question.class));
        CompletableFuture<Game> gameFuture = queryGateway.query(
                new GameQuery.GetGameByIdQuery(request.gameId()), QueryResponseTypes.instanceOf(Game.class));
        return questionFuture.thenCombine(gameFuture, (question, game) -> {
            validateParticipation(question, game, reporterId);
            return new Played(question, game);
        }).thenCompose(played -> {
            CompletableFuture<Topic> topicFuture = queryGateway.query(
                    new TopicQuery.GetTopicByIdQuery(played.question().topicId()),
                    QueryResponseTypes.instanceOf(Topic.class));
            CompletableFuture<List<EventEnvelope>> eventsFuture = queryGateway.query(
                            new GameQuery.GetGameEventsQuery(played.game().gameId()),
                            QueryResponseTypes.multipleInstancesOf(EventEnvelope.class))
                    .exceptionally(_ -> List.of());
            return topicFuture.thenCombine(eventsFuture, (topic, events) ->
                    new QuestionReportCommand.ReportQuestionCommand(
                            QuestionReportRules.threadId(questionId, reporterId), questionId,
                            played.question().topicId(), topic == null ? null : topic.creatorId(), reporterId,
                            played.game().gameId(), request.reasons(), normalizeComment(request.comment()),
                            request.language(), snapshotOf(events, played.game(), played.question(), request.language()),
                            reportedAt));
        });
    }

    private record Played(Question question, Game game) {
    }

    private static void validateParticipation(Question question, Game game, String reporterId) {
        if (game.status() != GameStatus.FINISHED) {
            throw notAllowed("La partie n'est pas terminée", question, game);
        }
        if (!Objects.equals(reporterId, game.player1Id()) && !Objects.equals(reporterId, game.player2Id())) {
            throw notAllowed("Le joueur n'a pas participé à cette partie", question, game);
        }
        boolean played = game.rounds() != null && game.rounds().stream()
                .anyMatch(round -> Objects.equals(question.questionId(), round.questionId()));
        if (!played || !Objects.equals(question.topicId(), game.topicId())) {
            throw notAllowed("La question n'a pas été jouée dans cette partie", question, game);
        }
    }

    private static BffProblem notAllowed(String detail, Question question, Game game) {
        return BffError.QUESTION_REPORT_NOT_ALLOWED.problem(detail)
                .with("questionId", question.questionId())
                .with("gameId", game.gameId());
    }

    private static QuestionReportSnapshot snapshotOf(List<EventEnvelope> envelopes, Game game, Question question,
                                                     @Nullable Language language) {
        GameEventResponse.RoundStartedEventResponse round = envelopes.stream()
                .map(EventEnvelope::payload)
                .filter(GameEvent.class::isInstance)
                .map(GameEvent.class::cast)
                .map(GameEventResponseMapper::toResponse)
                .flatMap(java.util.Optional::stream)
                .filter(GameEventResponse.RoundStartedEventResponse.class::isInstance)
                .map(GameEventResponse.RoundStartedEventResponse.class::cast)
                .filter(candidate -> Objects.equals(candidate.questionId(), question.questionId()))
                .findFirst()
                .orElse(null);
        if (round == null) {
            return QuestionReportSnapshot.current(question, language == null ? Language.FR : language);
        }
        Map<String, QuestionReportTranslation> translations = new LinkedHashMap<>();
        round.translations().forEach((code, content) ->
                translations.put(code, new QuestionReportTranslation(content.text(), content.answers())));
        String correctAnswer = game.rounds() == null ? null : game.rounds().stream()
                .filter(candidate -> Objects.equals(candidate.questionId(), question.questionId()))
                .map(GameRound::correctAnswer)
                .filter(Objects::nonNull)
                .map(Enum::name)
                .findFirst()
                .orElse(null);
        return new QuestionReportSnapshot(round.questionText(), round.imageUrl(), round.answers(), translations,
                correctAnswer, language == null ? null : language.code(), QuestionReportSnapshotSource.PLAYED);
    }

    private static @Nullable String normalizeComment(@Nullable String comment) {
        return comment == null || comment.isBlank() ? null : comment.trim();
    }

    /**
     * Où se trouve un signalement (lien d'une notification) : son sujet et sa question. Le contenu se lit ensuite dans
     * la file des signalements du sujet, réservée à son équipe.
     */
    public record ReportDetail(String topicId, String questionId) {}

    public CompletableFuture<ReportDetail> reportLocation(String reportId) {
        return queryGateway.query(new QuestionReportQuery.GetQuestionReportByIdQuery(reportId),
                        QueryResponseTypes.instanceOf(QuestionReport.class))
                .thenApply(report -> new ReportDetail(report.topicId(), report.questionId()));
    }
}
