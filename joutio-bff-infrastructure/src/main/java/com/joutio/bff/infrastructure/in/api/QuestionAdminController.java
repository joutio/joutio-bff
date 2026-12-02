package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.AdminReads;
import com.joutio.theme.domain.model.AdminQuestionDetailResponse;
import com.joutio.theme.domain.model.AdminTopicOptionResponse;
import com.joutio.theme.domain.model.QuestionAdminFilter;
import com.joutio.theme.domain.model.QuestionAdminSort;
import com.joutio.theme.domain.model.QuestionDifficulty;
import com.joutio.theme.domain.model.QuestionEditorPage;
import com.joutio.theme.domain.model.QuestionModerationFilter;
import com.joutio.theme.domain.model.QuestionReportSort;
import com.joutio.theme.domain.model.QuestionReportStats;
import com.joutio.theme.domain.model.QuestionReportStatus;
import com.joutio.theme.domain.model.QuestionReportSummaryFilter;
import com.joutio.theme.domain.model.QuestionStatus;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /api/admin} — lectures de la console sur les questions et leurs signalements ({@code ROLE_ADMIN}) : chacune
 * relaie une requête de theme ({@link AdminReads}). Les actions passent par le catalogue des commandes.
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class QuestionAdminController {

    private final AdminReads adminReads;

    public QuestionAdminController(AdminReads adminReads) {
        this.adminReads = adminReads;
    }

    @GetMapping("/questions")
    public CompletableFuture<ResponseEntity<QuestionEditorPage>> questions(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String topicId,
            @RequestParam(required = false) QuestionStatus status,
            @RequestParam(required = false) QuestionDifficulty difficulty,
            @RequestParam(required = false) QuestionModerationFilter moderation,
            @RequestParam(required = false) Boolean reportedOnly,
            @RequestParam(defaultValue = "RECENT_UPDATED") QuestionAdminSort sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        QuestionAdminFilter filter =
                new QuestionAdminFilter(q, topicId, status, difficulty, moderation, reportedOnly);
        return adminReads.questions(filter, sort, safePage(page), safeSize(size))
                .thenApply(ResponseEntity::ok);
    }

    @GetMapping("/questions/{questionId}")
    public CompletableFuture<ResponseEntity<AdminQuestionDetailResponse>> question(
            @PathVariable String questionId) {
        return adminReads.question(questionId).thenApply(ResponseEntity::ok);
    }

    @GetMapping("/question-topics")
    public CompletableFuture<ResponseEntity<List<AdminTopicOptionResponse>>> topics() {
        return adminReads.topicOptions().thenApply(ResponseEntity::ok);
    }

    @GetMapping("/question-reports")
    public CompletableFuture<ResponseEntity<QuestionEditorPage>> reports(
            @RequestParam(defaultValue = "OPEN") QuestionReportStatus status,
            @RequestParam(required = false) String topicId,
            @RequestParam(required = false) Boolean suspended,
            @RequestParam(defaultValue = "RECENT_REPORT") QuestionReportSort sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        QuestionReportSummaryFilter filter =
                new QuestionReportSummaryFilter(status, topicId, suspended);
        return adminReads.reportedQuestions(filter, sort, safePage(page), safeSize(size))
                .thenApply(ResponseEntity::ok);
    }

    @GetMapping("/question-reports/summary")
    public CompletableFuture<ResponseEntity<QuestionReportStats>> reportsSummary() {
        return adminReads.questionReportStats().thenApply(ResponseEntity::ok);
    }

    private static int safeSize(int size) {
        return Math.min(Math.max(size, 1), 100);
    }

    private static int safePage(int page) {
        return Math.max(page, 0);
    }
}
