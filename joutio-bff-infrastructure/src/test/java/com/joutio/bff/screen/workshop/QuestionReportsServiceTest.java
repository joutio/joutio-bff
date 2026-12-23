package com.joutio.bff.screen.workshop;

import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import com.joutio.theme.domain.model.QuestionReportReason;
import com.joutio.theme.domain.model.QuestionReportStatus;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.QuestionReport;
import com.joutio.theme.domain.query.QuestionReportThread;
import com.joutio.theme.domain.query.ReportedQuestion;
import com.joutio.theme.domain.query.TeamQuestionReport;
import com.joutio.theme.domain.query.TopicModeration;
import com.joutio.theme.domain.query.WorkshopTopic;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.topic;
import static com.joutio.bff.screen.workshop.WorkshopFixtures.NOW;
import static com.joutio.bff.screen.workshop.WorkshopFixtures.TOPIC;
import static com.joutio.bff.screen.workshop.WorkshopFixtures.french;
import static com.joutio.bff.screen.workshop.WorkshopFixtures.question;
import static com.joutio.bff.screen.workshop.WorkshopFixtures.report;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Les Signalements d'une question : contenu signalé s'il a changé, ouverts et leurs motifs, historique, file. */
class QuestionReportsServiceTest {

    private final TopicReads topics = mock(TopicReads.class);
    private final PlayerReads players = mock(PlayerReads.class);
    private final QuestionReportsService service = new QuestionReportsService(topics, players);

    @BeforeEach
    void reads() {
        when(players.settings(ME)).thenReturn(completedFuture(PlayerSettings.defaults(new PlayerIdentifier("me"))));
        when(topics.workshopTopic("t1", ME)).thenReturn(completedFuture(new WorkshopTopic(
                topic("t1", TopicStatus.PUBLISHED, "Rome", "me"), null, Set.of(), false, 7, 7, 30,
                TopicModeration.empty(TOPIC))));
        when(topics.editorQuestion("q1", ME)).thenReturn(completedFuture(
                question("q1", "ada", QuestionStatus.SUSPENDED, french("Capitale ?", "Paris"))));
    }

    @Test
    void the_open_reports_are_counted_by_reason_and_the_changed_content_is_shown() {
        thread(
                report("r2", QuestionReportStatus.OPEN, french("Capitale ?", "Lyon"), null,
                        QuestionReportReason.ANSWERS, QuestionReportReason.QUESTION),
                report("r1", QuestionReportStatus.OPEN, french("Capitale ?", "Lyon"), null,
                        QuestionReportReason.ANSWERS),
                report("r0", QuestionReportStatus.DISMISSED, french("Capitale ?", "Paris"), NOW,
                        QuestionReportReason.IMAGE));

        QuestionReportsScreen screen = service.screen(ME, "t1", "q1").join();

        assertThat(screen.queue()).containsExactly("q1");
        assertThat(screen.suspended()).isTrue();
        assertThat(screen.open()).extracting(OpenReportItem::reportId).containsExactly("r2", "r1");
        assertThat(screen.reasons()).containsExactly(
                new ReasonCountItem(QuestionReportReason.ANSWERS, 2),
                new ReasonCountItem(QuestionReportReason.QUESTION, 1));
        assertThat(screen.reported()).isNotNull();
        assertThat(screen.reported().question().answers()).containsEntry(
                com.joutio.theme.domain.model.QuestionChoice.A, "Lyon");
        assertThat(screen.history()).isEqualTo(new ReportHistoryItem(1, QuestionReportStatus.DISMISSED, NOW));
        assertThat(screen.highlight()).isNull();
    }

    @Test
    void an_unchanged_question_shows_no_reported_content() {
        thread(report("r1", QuestionReportStatus.OPEN, french("Capitale ?", "Paris"), null,
                QuestionReportReason.ANSWERS));

        assertThat(service.screen(ME, "t1", "q1").join().reported()).isNull();
    }

    @Test
    void a_report_from_a_notification_is_highlighted_even_once_closed() {
        thread(report("r1", QuestionReportStatus.RESOLVED, french("Capitale ?", "Lyon"), NOW,
                QuestionReportReason.ANSWERS));
        QuestionReport read = mock(QuestionReport.class);
        when(read.reportId()).thenReturn(new QuestionReportIdentifier("r1"));
        when(read.topicId()).thenReturn(TOPIC);
        when(read.questionId()).thenReturn(new QuestionIdentifier("q1"));
        when(topics.questionReport("r1")).thenReturn(completedFuture(read));

        QuestionReportsScreen screen = service.report(ME, "r1").join();

        assertThat(screen.highlight()).isEqualTo("r1");
        assertThat(screen.open()).isEmpty();
        assertThat(screen.reported()).isNotNull();
        assertThat(screen.history().lastOutcome()).isEqualTo(QuestionReportStatus.RESOLVED);
    }

    private void thread(TeamQuestionReport... reports) {
        QuestionReportThread thread = new QuestionReportThread(new QuestionIdentifier("q1"), TOPIC, List.of(reports), 3);
        when(topics.reportThread("q1", ME)).thenReturn(completedFuture(thread));
        when(topics.reportedQuestions("t1", ME)).thenReturn(completedFuture(List.of(new ReportedQuestion(
                question("q1", "ada", QuestionStatus.SUSPENDED, french("Capitale ?", "Paris")).question(), thread))));
    }
}
