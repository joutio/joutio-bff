package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.service.topic.Requesters;
import com.joutio.bff.application.query.Searches;
import com.joutio.bff.application.command.Command;
import com.joutio.bff.application.query.Read;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.command.QuestionReportCommand;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.exception.QuestionReportProblems;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.ModerationNote;
import com.joutio.theme.domain.model.QuestionDifficulty;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.model.QuestionSuspensionReason;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.model.SearchText;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.QuestionQuery;
import com.joutio.theme.domain.query.QuestionReport;
import com.joutio.theme.domain.query.QuestionReportQuery;
import com.joutio.theme.domain.query.QuestionReportStats;
import com.joutio.theme.domain.query.StaffQuestionDetail;
import com.joutio.theme.domain.query.StaffTopicOption;
import com.joutio.theme.domain.query.TopicQuery;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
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

    /** Tri du catalogue des questions. */
    public enum QuestionSort {
        RECENT_UPDATED,
        RECENT_CREATED
    }

    /** Une file de signalements : les ouverts seulement, ou tout ce qui a été signalé. */
    public enum QuestionReportQueue {
        OPEN,
        ALL
    }

    /** Tri d'une file de signalements. */
    public enum QuestionReportSort {
        /** Le dernier signalement le plus récent d'abord. */
        RECENT_REPORT,
        /** Le plus de signalements ouverts d'abord. */
        MOST_REPORTS
    }

    /** Le catalogue complet des questions : {@code q} cherche dans les textes, sans accents ni casse. */
    public record AdminQuestionsParams(@Nullable String q,
                                       @Nullable String topicId,
                                       @Nullable QuestionStatus status,
                                       @Nullable QuestionDifficulty difficulty,
                                       @Nullable Boolean reportedOnly,
                                       @Nullable QuestionSort sort,
                                       @Nullable @Min(0) Integer page,
                                       @Nullable @Min(1) @Max(100) Integer size) {

        public AdminQuestionsParams {
            reportedOnly = Objects.requireNonNullElse(reportedOnly, false);
            sort = Objects.requireNonNullElse(sort, QuestionSort.RECENT_UPDATED);
            page = Objects.requireNonNullElse(page, 0);
            size = Objects.requireNonNullElse(size, 20);
        }
    }

    public record AdminQuestionParams(@NotBlank String questionId) {
    }

    public record AdminQuestionReportsParams(@Nullable QuestionReportQueue status,
                                             @Nullable String topicId,
                                             @Nullable Boolean suspended,
                                             @Nullable QuestionReportSort sort,
                                             @Nullable @Min(0) Integer page,
                                             @Nullable @Min(1) @Max(100) Integer size) {

        public AdminQuestionReportsParams {
            status = Objects.requireNonNullElse(status, QuestionReportQueue.OPEN);
            suspended = Objects.requireNonNullElse(suspended, false);
            sort = Objects.requireNonNullElse(sort, QuestionReportSort.RECENT_REPORT);
            page = Objects.requireNonNullElse(page, 0);
            size = Objects.requireNonNullElse(size, 20);
        }
    }

    @Bean
    Read<AdminQuestionsParams> adminQuestions() {
        return Read.page("admin-questions", AdminQuestionsParams.class, EditorQuestion.class)
                .query((_, params) -> {
                    List<FilterRequest> filters = new ArrayList<>();
                    if (params.q() != null && !params.q().isBlank()) {
                        filters.add(Searches.contains("searchText", SearchText.of(params.q()).value()));
                    }
                    if (params.topicId() != null) {
                        filters.add(Searches.equalTo("topicId", params.topicId()));
                    }
                    if (params.status() != null) {
                        filters.add(Searches.equalTo("status", params.status().name()));
                    }
                    if (params.difficulty() != null) {
                        filters.add(Searches.equalTo("difficulty", params.difficulty().name()));
                    }
                    if (params.reportedOnly()) {
                        filters.add(Searches.greaterThan("totalReports", 0));
                    }
                    SortRequest order = Searches.descending("updatedAt");
                    if (params.sort() == QuestionSort.RECENT_CREATED) {
                        order = Searches.descending("createdAt");
                    }
                    return new QuestionQuery.SearchEditorQuestionsQuery(
                            Searches.of(filters, order, params.page(), params.size()));
                })
                .admin();
    }

    /** La file des questions signalées, groupée par question. */
    @Bean
    Read<AdminQuestionReportsParams> adminQuestionReports() {
        return Read.page("admin-question-reports", AdminQuestionReportsParams.class, EditorQuestion.class)
                .query((_, params) -> {
                    String counted = "totalReports";
                    if (params.status() == QuestionReportQueue.OPEN) {
                        counted = "openReports";
                    }
                    List<FilterRequest> filters = new ArrayList<>();
                    filters.add(Searches.greaterThan(counted, 0));
                    if (params.topicId() != null) {
                        filters.add(Searches.equalTo("topicId", params.topicId()));
                    }
                    if (params.suspended()) {
                        filters.add(Searches.equalTo("status", QuestionStatus.SUSPENDED.name()));
                    }
                    SortRequest order = Searches.descending("lastReportedAt");
                    if (params.sort() == QuestionReportSort.MOST_REPORTS) {
                        order = Searches.descending("openReports");
                    }
                    return new QuestionQuery.SearchEditorQuestionsQuery(
                            Searches.of(filters, order, params.page(), params.size()));
                })
                .admin();
    }

    @Bean
    Read<AdminQuestionParams> adminQuestion() {
        return Read.one("admin-question", AdminQuestionParams.class, StaffQuestionDetail.class)
                .query((_, params) -> new QuestionQuery.GetStaffQuestionDetailQuery(
                        new QuestionIdentifier(params.questionId())))
                .admin();
    }

    @Bean
    Read<Read.NoParams> adminQuestionTopics() {
        return Read.list("admin-question-topics", Read.NoParams.class, StaffTopicOption.class)
                .query((_, _) -> new TopicQuery.GetStaffTopicOptionsQuery())
                .admin();
    }

    @Bean
    Read<Read.NoParams> adminQuestionReportStats() {
        return Read.one("admin-question-report-stats", Read.NoParams.class, QuestionReportStats.class)
                .query((_, _) -> new QuestionReportQuery.GetQuestionReportStatsQuery())
                .admin();
    }
}
