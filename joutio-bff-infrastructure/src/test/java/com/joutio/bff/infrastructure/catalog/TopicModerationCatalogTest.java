package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.policy.PremiumAccessPolicy;
import com.joutio.bff.application.service.topic.Requesters;
import com.joutio.bff.application.command.Caller;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.command.QuestionReportCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import com.joutio.theme.domain.identifier.QuestionReportThreadIdentifier;
import com.joutio.theme.domain.model.ModerationNote;
import com.joutio.theme.domain.model.QuestionSuspensionReason;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.query.QuestionReport;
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
    private final Requesters requesters = new Requesters(premium);
    private final QueryGateway queries = mock(QueryGateway.class);

    @Test
    void moderation_actions_are_reserved_to_administrators() {
        assertThat(catalog.suspendQuestion().adminOnly()).isTrue();
        assertThat(catalog.updateTopicOfficial().adminOnly()).isTrue();
        assertThat(catalog.closeTopic().adminOnly()).isTrue();
        assertThat(catalog.reopenTopic().adminOnly()).isTrue();
        assertThat(catalog.resolveQuestionReport(requesters, queries).adminOnly()).isFalse();
    }

    @Test
    void suspend_question_is_a_manual_suspension_by_staff() {
        Object command = catalog.suspendQuestion()
                .command(new Caller("admin-1", true),
                        new TopicModerationCatalog.SuspendQuestionRequest("q1", "Contenu douteux"))
                .toCompletableFuture()
                .join();

        QuestionCommand.SuspendQuestionCommand suspend = (QuestionCommand.SuspendQuestionCommand) command;
        assertThat(suspend.questionId()).isEqualTo(new QuestionIdentifier("q1"));
        assertThat(suspend.requester()).isEqualTo(Requester.staff(new PlayerIdentifier("admin-1")));
        assertThat(suspend.reason()).isEqualTo(QuestionSuspensionReason.MANUAL);
        assertThat(suspend.note()).isEqualTo(new ModerationNote("Contenu douteux"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void resolve_question_report_targets_the_thread_read_at_theme() {
        when(premium.premium("u1")).thenReturn(CompletableFuture.completedFuture(false));
        QuestionReportIdentifier reportId = new QuestionReportIdentifier("r1");
        QuestionReportThreadIdentifier threadId = QuestionReportThreadIdentifier.of(new QuestionIdentifier("q1"));
        QuestionReport report = mock(QuestionReport.class);
        when(report.reportId()).thenReturn(reportId);
        when(report.threadId()).thenReturn(threadId);
        when(queries.query(eq(new QuestionReportQuery.GetQuestionReportQuery(reportId)), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(report));

        Object command = catalog.resolveQuestionReport(requesters, queries)
                .command(Caller.player("u1"), new TopicModerationCatalog.QuestionReportDecisionRequest("r1", null))
                .toCompletableFuture()
                .join();

        QuestionReportCommand.ResolveQuestionReportCommand resolve =
                (QuestionReportCommand.ResolveQuestionReportCommand) command;
        assertThat(resolve.threadId()).isEqualTo(threadId);
        assertThat(resolve.requester()).isEqualTo(Requester.player(new PlayerIdentifier("u1"), false));
    }
}
