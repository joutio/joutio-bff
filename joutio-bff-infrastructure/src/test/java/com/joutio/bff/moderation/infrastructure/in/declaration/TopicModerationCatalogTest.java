package com.joutio.bff.moderation.infrastructure.in.declaration;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.ResolveQuestionReportRequest;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.SuspendQuestionRequest;
import com.joutio.bff.report.application.port.in.ReadQuestionReportUseCase;
import com.joutio.bff.report.domain.model.ReadQuestionReportQuery;
import com.joutio.bff.topic.FakeAuthorPort;
import com.joutio.bff.topic.application.service.AuthorService;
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
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TopicModerationCatalogTest {

    private final TopicModerationCatalog catalog = new TopicModerationCatalog();
    private final AuthorService requesters = new AuthorService(new FakeAuthorPort());
    private final ReadQuestionReportUseCase reports = mock(ReadQuestionReportUseCase.class);

    @Test
    void moderation_actions_are_reserved_to_administrators() {
        assertThat(catalog.suspendQuestion().adminOnly()).isTrue();
        assertThat(catalog.updateTopicOfficial().adminOnly()).isTrue();
        assertThat(catalog.closeTopic().adminOnly()).isTrue();
        assertThat(catalog.reopenTopic().adminOnly()).isTrue();
        assertThat(catalog.resolveQuestionReport(requesters, reports).adminOnly()).isFalse();
    }

    @Test
    void suspend_question_is_a_manual_suspension_by_staff() {
        Object command = catalog.suspendQuestion()
                .command(TestSessions.admin("admin-1"),
                        new SuspendQuestionRequest("q1", "Contenu douteux"))
                .toCompletableFuture()
                .join();

        QuestionCommand.SuspendQuestionCommand suspend = (QuestionCommand.SuspendQuestionCommand) command;
        assertThat(suspend.questionId()).isEqualTo(new QuestionIdentifier("q1"));
        assertThat(suspend.requester()).isEqualTo(Requester.staff(new PlayerIdentifier("admin-1")));
        assertThat(suspend.reason()).isEqualTo(QuestionSuspensionReason.MANUAL);
        assertThat(suspend.note()).isEqualTo(new ModerationNote("Contenu douteux"));
    }

    @Test
    void resolve_question_report_targets_the_thread_of_the_read_report() {
        QuestionReportIdentifier reportId = new QuestionReportIdentifier("r1");
        QuestionReportThreadIdentifier threadId = QuestionReportThreadIdentifier.of(new QuestionIdentifier("q1"));
        QuestionReport report = mock(QuestionReport.class);
        when(report.reportId()).thenReturn(reportId);
        when(report.threadId()).thenReturn(threadId);
        when(reports.questionReport(new ReadQuestionReportQuery(reportId))).thenReturn(CompletableFuture.completedFuture(report));

        Object command = catalog.resolveQuestionReport(requesters, reports)
                .command(TestSessions.player("u1"), new ResolveQuestionReportRequest("r1", null))
                .toCompletableFuture()
                .join();

        QuestionReportCommand.ResolveQuestionReportCommand resolve =
                (QuestionReportCommand.ResolveQuestionReportCommand) command;
        assertThat(resolve.threadId()).isEqualTo(threadId);
        assertThat(resolve.requester()).isEqualTo(Requester.player(new PlayerIdentifier("u1"), false));
    }
}
