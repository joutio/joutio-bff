package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.PremiumAccessPolicy;
import com.joutio.bff.application.command.Command;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.command.QuestionReportCommand;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.model.QuestionReport;
import com.joutio.theme.domain.model.QuestionReportResolution;
import com.joutio.theme.domain.model.QuestionReportRules;
import com.joutio.theme.domain.model.QuestionSuspensionReason;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.query.QuestionReportQuery;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;

/**
 * Modération des sujets et des questions (avenant du 2026-12-02 de l'ADR 0002). Les actions sans équivalent dans
 * l'atelier sont réservées aux administrateurs ({@link Command#admin()}) et envoyées en staff ; la résolution d'un
 * signalement sert aussi l'équipe du sujet, en staff pour un administrateur.
 */
@Configuration(proxyBeanMethods = false)
public class TopicModerationCatalog {

    public record SuspendQuestionRequest(@NotBlank String questionId,
                                         @Nullable @Size(max = QuestionReportRules.MAX_NOTE_LENGTH) String note) {
    }

    public record SetTopicOfficialRequest(@NotBlank String topicId, boolean official) {
    }

    /** Motif communiqué à l'auteur (exposé des motifs, DSA art. 17). */
    public record CloseTopicRequest(@NotBlank String topicId, @NotBlank @Size(max = 500) String reason) {
    }

    public record ReopenTopicRequest(@NotBlank String topicId) {
    }

    /** Un signalement, désigné par son id : le BFF retrouve son fil (paire question × signalant) chez theme. */
    public record ResolveQuestionReportRequest(
            @NotBlank String reportId,
            @NotNull QuestionReportResolution resolution,
            @Nullable @Size(max = QuestionReportRules.MAX_NOTE_LENGTH) String note) {
    }

    @Bean
    Command<SuspendQuestionRequest> suspendQuestion() {
        return Command.of("suspend-question", SuspendQuestionRequest.class, (user, body) ->
                new QuestionCommand.SuspendQuestionCommand(body.questionId(), Requester.staff(user),
                        QuestionSuspensionReason.MANUAL, body.note(), null)).admin();
    }

    @Bean
    Command<SetTopicOfficialRequest> setTopicOfficial() {
        return Command.of("set-topic-official", SetTopicOfficialRequest.class, (user, body) ->
                new TopicCommand.SetTopicOfficialCommand(body.topicId(), Requester.staff(user), body.official()))
                .admin();
    }

    /** Le sujet repasse en brouillon, publication bloquée ; l'auteur reçoit le motif. */
    @Bean
    Command<CloseTopicRequest> closeTopic() {
        return Command.of("close-topic", CloseTopicRequest.class, (user, body) ->
                new TopicCommand.CloseTopicCommand(body.topicId(), Requester.staff(user), body.reason().trim()))
                .admin();
    }

    @Bean
    Command<ReopenTopicRequest> reopenTopic() {
        return Command.of("reopen-topic", ReopenTopicRequest.class, (user, body) ->
                new TopicCommand.ReopenTopicCommand(body.topicId(), Requester.staff(user))).admin();
    }

    /**
     * Idempotent sur un signalement déjà clos ; les droits sont vérifiés par le fil, depuis le {@code Requester}. Le
     * client ne connaît pas le signalant : le fil se déduit du signalement lu chez theme.
     */
    @Bean
    Command<ResolveQuestionReportRequest> resolveQuestionReport(PremiumAccessPolicy premium, QueryGateway queries) {
        return Command.preparedFor("resolve-question-report", ResolveQuestionReportRequest.class,
                (caller, body) -> queries.query(new QuestionReportQuery.GetQuestionReportByIdQuery(body.reportId()),
                                QueryResponseTypes.instanceOf(QuestionReport.class))
                        .thenCombine(TopicCatalog.requester(premium, caller), (report, requester) ->
                                new QuestionReportCommand.ResolveQuestionReportCommand(
                                        QuestionReportRules.threadId(report.questionId(), report.reporterId()),
                                        body.reportId(), body.resolution(), requester, body.note(), Instant.now())));
    }
}
