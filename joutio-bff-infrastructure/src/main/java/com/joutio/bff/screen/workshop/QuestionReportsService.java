package com.joutio.bff.screen.workshop;

import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.exception.QuestionReportProblems;
import com.joutio.theme.domain.model.QuestionReportSnapshot;
import com.joutio.theme.domain.model.QuestionReportStatus;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.QuestionReport;
import com.joutio.theme.domain.query.QuestionReportThread;
import com.joutio.theme.domain.query.ReportedQuestion;
import com.joutio.theme.domain.query.TeamQuestionReport;
import com.joutio.theme.domain.query.WorkshopQuestion;
import com.joutio.theme.domain.query.WorkshopTopic;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Lit les Signalements d'une question, ouverts depuis la file de modération ou depuis le lien d'une notification (un
 * signalement). Theme refuse qui ne gère pas le sujet ; la différence entre contenu signalé et actuel est une règle de
 * theme ({@link QuestionReportSnapshot#differsFrom}).
 */
@Service
public class QuestionReportsService {

    private final TopicReads topics;
    private final PlayerReads players;

    public QuestionReportsService(TopicReads topics, PlayerReads players) {
        this.topics = topics;
        this.players = players;
    }

    public CompletableFuture<QuestionReportsScreen> screen(UserIdentifier playerId, String topicId, String questionId) {
        return screen(playerId, topicId, questionId, null);
    }

    /** L'écran de la question de ce signalement, le signalement mis en avant. */
    public CompletableFuture<QuestionReportsScreen> report(UserIdentifier playerId, String reportId) {
        return topics.questionReport(reportId).thenCompose(report -> {
            if (report == null) {
                throw new QuestionReportProblems.QuestionReportNotFoundProblem(reportId);
            }
            return screen(playerId, report.topicId().value(), report.questionId().value(), report);
        });
    }

    private CompletableFuture<QuestionReportsScreen> screen(UserIdentifier playerId, String topicId, String questionId,
                                                           @Nullable QuestionReport highlight) {
        CompletableFuture<WorkshopTopic> workshop = topics.workshopTopic(topicId, playerId);
        CompletableFuture<PlayerSettings> settings = players.settings(playerId);
        CompletableFuture<WorkshopQuestion> question = topics.editorQuestion(questionId, playerId);
        CompletableFuture<QuestionReportThread> thread = topics.reportThread(questionId, playerId);
        CompletableFuture<List<ReportedQuestion>> queue = topics.reportedQuestions(topicId, playerId);
        return CompletableFuture.allOf(workshop, settings, question, thread, queue).thenApply(_ -> {
            Language language = settings.join().language();
            EditorQuestion current = question.join().question();
            List<TeamQuestionReport> reports = reportsOf(thread.join());
            List<TeamQuestionReport> open = reports.stream()
                    .filter(report -> report.status() == QuestionReportStatus.OPEN)
                    .toList();
            return new QuestionReportsScreen(
                    TopicItem.of(workshop.join().topic(), language),
                    queue.join().stream().map(reported -> reported.question().questionId().value()).toList(),
                    WorkshopQuestionView.of(current.questionId(), current.contents(), current.imageUrl(), language),
                    current.correctAnswer(),
                    current.status() == QuestionStatus.SUSPENDED,
                    reportedContent(current, compared(reports, open, highlight), language),
                    open.stream().map(OpenReportItem::of).toList(),
                    ReasonCountItem.of(open),
                    ReportHistoryItem.of(reports),
                    highlightOf(highlight));
        });
    }

    /** Le signalement dont on compare le contenu : celui mis en avant, à défaut le plus récent ouvert. */
    private static Optional<TeamQuestionReport> compared(List<TeamQuestionReport> reports,
                                                         List<TeamQuestionReport> open,
                                                         @Nullable QuestionReport highlight) {
        if (highlight != null) {
            return reports.stream().filter(report -> report.reportId().equals(highlight.reportId())).findFirst();
        }
        return open.stream().findFirst();
    }

    /** Le contenu signalé s'il diffère de la question actuelle, dans la langue du lecteur. */
    private static @Nullable ReportedContentItem reportedContent(EditorQuestion current,
                                                                 Optional<TeamQuestionReport> compared,
                                                                 Language language) {
        return compared
                .filter(report -> report.snapshot().differsFrom(current.contents(), current.correctAnswer(),
                        current.imageUrl(), report.language()))
                .map(report -> {
                    QuestionReportSnapshot snapshot = report.snapshot();
                    return new ReportedContentItem(
                            WorkshopQuestionView.of(current.questionId(), snapshot.contents(), snapshot.imageUrl(),
                                    language),
                            snapshot.correctAnswer());
                })
                .orElse(null);
    }

    private static List<TeamQuestionReport> reportsOf(@Nullable QuestionReportThread thread) {
        if (thread == null) {
            return List.of();
        }
        return thread.reports();
    }

    private static @Nullable String highlightOf(@Nullable QuestionReport highlight) {
        if (highlight == null) {
            return null;
        }
        return highlight.reportId().value();
    }
}
