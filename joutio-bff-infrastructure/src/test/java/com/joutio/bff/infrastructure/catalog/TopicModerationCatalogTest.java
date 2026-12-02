package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.PremiumAccessPolicy;
import com.joutio.bff.application.command.Caller;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.command.QuestionReportCommand;
import com.joutio.theme.domain.model.QuestionReport;
import com.joutio.theme.domain.model.QuestionReportResolution;
import com.joutio.theme.domain.model.QuestionReportRules;
import com.joutio.theme.domain.model.QuestionSuspensionReason;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.query.QuestionReportQuery;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TopicModerationCatalogTest {

    private final TopicModerationCatalog catalog = new TopicModerationCatalog();
    private final PremiumAccessPolicy premium = mock(PremiumAccessPolicy.class);
    private final QueryGateway queries = mock(QueryGateway.class);

    @Test
    void moderation_actions_are_reserved_to_administrators() {
        assertThat(catalog.suspendQuestion().adminOnly()).isTrue();
        assertThat(catalog.setTopicOfficial().adminOnly()).isTrue();
        assertThat(catalog.closeTopic().adminOnly()).isTrue();
        assertThat(catalog.reopenTopic().adminOnly()).isTrue();
        assertThat(catalog.resolveQuestionReport(premium, queries).adminOnly()).isFalse();
    }

    @Test
    void suspend_question_is_a_manual_suspension_by_staff() {
        Object command = catalog.suspendQuestion().command(new Caller("admin-1", true),
                new TopicModerationCatalog.SuspendQuestionRequest("q1", "Contenu douteux")).toCompletableFuture().join();

        assertThat(command).isEqualTo(new QuestionCommand.SuspendQuestionCommand("q1", Requester.staff("admin-1"),
                QuestionSuspensionReason.MANUAL, "Contenu douteux", null));
    }

    @Test
    @SuppressWarnings("unchecked")
    void resolve_question_report_targets_the_thread_of_the_reporter_read_at_theme() {
        when(premium.premium("u1")).thenReturn(CompletableFuture.completedFuture(false));
        QuestionReport report = mock(QuestionReport.class);
        when(report.questionId()).thenReturn("q1");
        when(report.reporterId()).thenReturn("reporter");
        when(queries.query(eq(new QuestionReportQuery.GetQuestionReportByIdQuery("r1")), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(report));

        Object command = catalog.resolveQuestionReport(premium, queries).command(Caller.player("u1"),
                new TopicModerationCatalog.ResolveQuestionReportRequest("r1",
                        QuestionReportResolution.DISMISSED, null)).toCompletableFuture().join();

        QuestionReportCommand.ResolveQuestionReportCommand resolve =
                (QuestionReportCommand.ResolveQuestionReportCommand) command;
        assertThat(resolve.threadId()).isEqualTo(QuestionReportRules.threadId("q1", "reporter"));
        assertThat(resolve.requester()).isEqualTo(Requester.player("u1", false));
    }
}
