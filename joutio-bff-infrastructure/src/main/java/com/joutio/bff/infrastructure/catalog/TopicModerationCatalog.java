package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.Requesters;
import com.joutio.bff.application.command.Caller;
import com.joutio.bff.application.command.Command;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.command.QuestionReportCommand;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.exception.QuestionReportProblems;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.ModerationNote;
import com.joutio.theme.domain.model.QuestionSuspensionReason;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.query.QuestionReport;
import com.joutio.theme.domain.query.QuestionReportQuery;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

/**
 * Modération des sujets et des questions (avenant du 2026-12-02 de l'ADR 0002). Les actions sans équivalent dans
 * l'atelier sont réservées aux administrateurs ({@link Command#admin()}) et envoyées en staff ; le traitement d'un
 * signalement sert aussi l'équipe du sujet, en staff pour un administrateur.
 */
@Configuration(proxyBeanMethods = false)
public class TopicModerationCatalog {

    public record SuspendQuestionRequest(@NotBlank String questionId,
                                         @Nullable @Size(max = ModerationNote.MAX_LENGTH) String note) {
    }

    public record TopicOfficialRequest(@NotBlank String topicId, boolean official) {
    }

    /** Motif communiqué à l'auteur (exposé des motifs, DSA art. 17). */
    public record CloseTopicRequest(@NotBlank String topicId,
                                    @NotBlank @Size(max = ModerationNote.MAX_LENGTH) String reason) {
    }

    public record ReopenTopicRequest(@NotBlank String topicId) {
    }

    /** Un signalement, désigné par son id : le BFF retrouve son fil chez theme. */
    public record QuestionReportDecisionRequest(@NotBlank String reportId,
                                                @Nullable @Size(max = ModerationNote.MAX_LENGTH) String note) {
    }

    @Bean
    Command<SuspendQuestionRequest> suspendQuestion() {
        return Command.of("suspend-question", SuspendQuestionRequest.class, (user, body) ->
                new QuestionCommand.SuspendQuestionCommand(
                        new QuestionIdentifier(body.questionId()),
                        staff(user),
                        QuestionSuspensionReason.MANUAL,
                        TopicCatalog.note(body.note()),
                        null,
                        Instant.now())).admin();
    }

    @Bean
    Command<TopicOfficialRequest> updateTopicOfficial() {
        return Command.of("update-topic-official", TopicOfficialRequest.class, (user, body) ->
                new TopicCommand.UpdateTopicOfficialCommand(
                        new TopicIdentifier(body.topicId()),
                        staff(user),
                        body.official(),
                        Instant.now())).admin();
    }

    /** Le sujet repasse en brouillon, publication bloquée ; l'auteur reçoit le motif. */
    @Bean
    Command<CloseTopicRequest> closeTopic() {
        return Command.of("close-topic", CloseTopicRequest.class, (user, body) ->
                new TopicCommand.CloseTopicCommand(
                        new TopicIdentifier(body.topicId()),
                        staff(user),
                        new ModerationNote(body.reason()),
                        Instant.now())).admin();
    }

    @Bean
    Command<ReopenTopicRequest> reopenTopic() {
        return Command.of("reopen-topic", ReopenTopicRequest.class, (user, body) ->
                new TopicCommand.ReopenTopicCommand(
                        new TopicIdentifier(body.topicId()),
                        staff(user),
                        Instant.now())).admin();
    }

    /** Le signalement est fondé ; sans effet sur un signalement déjà clos. Gestionnaire du sujet (theme). */
    @Bean
    Command<QuestionReportDecisionRequest> resolveQuestionReport(Requesters requesters, QueryGateway queries) {
        return Command.preparedFor("resolve-question-report", QuestionReportDecisionRequest.class, (caller, body) ->
                report(queries, body.reportId())
                        .thenCombine(requesters.of(caller), (report, requester) ->
                                new QuestionReportCommand.ResolveQuestionReportCommand(
                                        report.threadId(),
                                        report.reportId(),
                                        requester,
                                        TopicCatalog.note(body.note()),
                                        Instant.now())));
    }

    /** Le signalement est écarté ; sans effet sur un signalement déjà clos. Gestionnaire du sujet (theme). */
    @Bean
    Command<QuestionReportDecisionRequest> dismissQuestionReport(Requesters requesters, QueryGateway queries) {
        return Command.preparedFor("dismiss-question-report", QuestionReportDecisionRequest.class, (caller, body) ->
                report(queries, body.reportId())
                        .thenCombine(requesters.of(caller), (report, requester) ->
                                new QuestionReportCommand.DismissQuestionReportCommand(
                                        report.threadId(),
                                        report.reportId(),
                                        requester,
                                        TopicCatalog.note(body.note()),
                                        Instant.now())));
    }

    /** Le client ne connaît pas le fil : il se lit dans le signalement. */
    private static CompletableFuture<QuestionReport> report(QueryGateway queries, String reportId) {
        QuestionReportIdentifier id = new QuestionReportIdentifier(reportId);
        return queries.query(new QuestionReportQuery.GetQuestionReportQuery(id),
                        QueryResponseTypes.instanceOf(QuestionReport.class))
                .thenApply(report -> {
                    if (report == null) {
                        throw new QuestionReportProblems.QuestionReportNotFoundProblem(reportId);
                    }
                    return report;
                });
    }

    private static Requester staff(String userId) {
        return Requester.staff(new PlayerIdentifier(userId));
    }
}
