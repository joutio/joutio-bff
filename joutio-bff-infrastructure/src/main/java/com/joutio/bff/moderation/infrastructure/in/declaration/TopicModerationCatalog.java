package com.joutio.bff.moderation.infrastructure.in.declaration;

import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.CloseTopicRequest;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.DismissQuestionReportRequest;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.GetStaffQuestionDetailRequest;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.ReopenTopicRequest;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.ResolveQuestionReportRequest;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.SearchQuestionReportsRequest;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.SearchQuestionsRequest;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.SuspendQuestionRequest;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.UpdateTopicOfficialRequest;
import com.joutio.bff.report.domain.port.in.ReadQuestionReportUseCase;
import com.joutio.bff.topic.domain.port.in.PrepareRequesterUseCase;
import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.QuestionReportQuery;
import com.joutio.theme.domain.query.QuestionReportStats;
import com.joutio.theme.domain.query.StaffQuestionDetail;
import com.joutio.theme.domain.query.StaffTopicOption;
import com.joutio.theme.domain.query.TopicQuery;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Modération des sujets et des questions (avenant du 2026-12-02 de l'ADR 0002). Les actions sans équivalent dans
 * l'atelier sont réservées aux administrateurs ({@link CommandDeclaration#admin()}) et envoyées en staff ; le traitement d'un
 * signalement sert aussi l'équipe du sujet, en staff pour un administrateur.
 */
@Configuration(proxyBeanMethods = false)
@PrimaryAdapter
public class TopicModerationCatalog {

    @Bean
    CommandDeclaration<SuspendQuestionRequest> suspendQuestion() {
        return CommandDeclaration.of("suspend-question", SuspendQuestionRequest.class, (user, body) -> body.toCommand(user))
                .admin();
    }

    @Bean
    CommandDeclaration<UpdateTopicOfficialRequest> updateTopicOfficial() {
        return CommandDeclaration.of("update-topic-official", UpdateTopicOfficialRequest.class, (user, body) -> body.toCommand(user))
                .admin();
    }

    /** Le sujet repasse en brouillon, publication bloquée ; l'auteur reçoit le motif. */
    @Bean
    CommandDeclaration<CloseTopicRequest> closeTopic() {
        return CommandDeclaration.of("close-topic", CloseTopicRequest.class, (user, body) -> body.toCommand(user))
                .admin();
    }

    @Bean
    CommandDeclaration<ReopenTopicRequest> reopenTopic() {
        return CommandDeclaration.of("reopen-topic", ReopenTopicRequest.class, (user, body) -> body.toCommand(user))
                .admin();
    }

    /** Le signalement est fondé ; sans effet sur un signalement déjà clos. Gestionnaire du sujet (theme). */
    @Bean
    CommandDeclaration<ResolveQuestionReportRequest> resolveQuestionReport(PrepareRequesterUseCase requesters,
                                                                           ReadQuestionReportUseCase reports) {
        return CommandDeclaration.preparedFor("resolve-question-report", ResolveQuestionReportRequest.class,
                (caller, body) -> {
                    QuestionReportIdentifier reportId = new QuestionReportIdentifier(body.reportId());
                    return reports.questionReport(reportId)
                            .thenCombine(requesters.requester(caller), body::toCommand);
                });
    }

    /** Le signalement est écarté ; sans effet sur un signalement déjà clos. Gestionnaire du sujet (theme). */
    @Bean
    CommandDeclaration<DismissQuestionReportRequest> dismissQuestionReport(PrepareRequesterUseCase requesters,
                                                                           ReadQuestionReportUseCase reports) {
        return CommandDeclaration.preparedFor("dismiss-question-report", DismissQuestionReportRequest.class,
                (caller, body) -> {
                    QuestionReportIdentifier reportId = new QuestionReportIdentifier(body.reportId());
                    return reports.questionReport(reportId)
                            .thenCombine(requesters.requester(caller), body::toCommand);
                });
    }

    /** Le catalogue complet des questions. */
    @Bean
    QueryDeclaration<SearchQuestionsRequest> adminQuestions() {
        return QueryDeclaration.page("admin-questions", SearchQuestionsRequest.class, EditorQuestion.class)
                .query((_, params) -> params.toQuery().toEditorQuestionsQuery())
                .admin();
    }

    /** La file des questions signalées, groupée par question. */
    @Bean
    QueryDeclaration<SearchQuestionReportsRequest> adminQuestionReports() {
        return QueryDeclaration.page("admin-question-reports", SearchQuestionReportsRequest.class, EditorQuestion.class)
                .query((_, params) -> params.toQuery().toEditorQuestionsQuery())
                .admin();
    }

    @Bean
    QueryDeclaration<GetStaffQuestionDetailRequest> adminQuestion() {
        return QueryDeclaration.one("admin-question", GetStaffQuestionDetailRequest.class, StaffQuestionDetail.class)
                .query((_, params) -> params.toQuery())
                .admin();
    }

    @Bean
    QueryDeclaration<QueryDeclaration.NoParams> adminQuestionTopics() {
        return QueryDeclaration.list("admin-question-topics", QueryDeclaration.NoParams.class, StaffTopicOption.class)
                .query((_, _) -> new TopicQuery.GetStaffTopicOptionsQuery())
                .admin();
    }

    @Bean
    QueryDeclaration<QueryDeclaration.NoParams> adminQuestionReportStats() {
        return QueryDeclaration.one("admin-question-report-stats", QueryDeclaration.NoParams.class, QuestionReportStats.class)
                .query((_, _) -> new QuestionReportQuery.GetQuestionReportStatsQuery())
                .admin();
    }
}
