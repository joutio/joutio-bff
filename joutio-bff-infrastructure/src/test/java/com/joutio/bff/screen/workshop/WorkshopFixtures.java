package com.joutio.bff.screen.workshop;

import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.QuestionAnswers;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.QuestionContent;
import com.joutio.theme.domain.model.QuestionContents;
import com.joutio.theme.domain.model.QuestionReportReason;
import com.joutio.theme.domain.model.QuestionReportReasons;
import com.joutio.theme.domain.model.QuestionReportSnapshot;
import com.joutio.theme.domain.model.QuestionReportStatus;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.model.QuestionText;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.Question;
import com.joutio.theme.domain.query.QuestionReportCount;
import com.joutio.theme.domain.query.TeamQuestionReport;
import com.joutio.theme.domain.query.WorkshopQuestion;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Les questions et signalements de l'atelier, tels que theme les sert. */
final class WorkshopFixtures {

    static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");
    static final TopicIdentifier TOPIC = new TopicIdentifier("t1");

    private WorkshopFixtures() {
    }

    static QuestionContents french(String text, String answer) {
        return QuestionContents.of(List.of(new QuestionContent(Language.FR, new QuestionText(text),
                new QuestionAnswers(Map.of(QuestionChoice.A, answer, QuestionChoice.B, "b", QuestionChoice.C, "c",
                        QuestionChoice.D, "d")), null)));
    }

    static WorkshopQuestion question(String questionId, String authorId, QuestionStatus status,
                                     QuestionContents contents) {
        QuestionIdentifier id = new QuestionIdentifier(questionId);
        Question question = Question.builder()
                .questionId(id)
                .topicId(TOPIC)
                .contents(contents)
                .correctAnswer(QuestionChoice.A)
                .status(status)
                .creatorId(new PlayerIdentifier(authorId))
                .createdAt(NOW)
                .updatedAt(NOW)
                .build();
        return new WorkshopQuestion(EditorQuestion.of(question, QuestionReportCount.none(id, TOPIC)), Set.of());
    }

    static TeamQuestionReport report(String reportId, QuestionReportStatus status, QuestionContents snapshot,
                                     @Nullable Instant reviewedAt, QuestionReportReason... reasons) {
        return new TeamQuestionReport(new QuestionReportIdentifier(reportId),
                new QuestionReportReasons(Set.of(reasons)), null, Language.FR,
                new QuestionReportSnapshot(snapshot, QuestionChoice.A, null), status, NOW, reviewedAt, null);
    }
}
