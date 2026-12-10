package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.AdminReads;
import com.joutio.bff.application.AdminReads.QuestionSort;
import com.joutio.bff.application.AdminReads.ReportQueue;
import com.joutio.bff.application.AdminReads.ReportSort;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.theme.domain.model.QuestionDifficulty;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.QuestionReportStats;
import com.joutio.theme.domain.query.StaffQuestionDetail;
import com.joutio.theme.domain.query.StaffTopicOption;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.CompletableFuture;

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
    public CompletableFuture<ResponseEntity<SearchResponse<EditorQuestion>>> questions(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String topicId,
            @RequestParam(required = false) QuestionStatus status,
            @RequestParam(required = false) QuestionDifficulty difficulty,
            @RequestParam(defaultValue = "false") boolean reportedOnly,
            @RequestParam(defaultValue = "RECENT_UPDATED") QuestionSort sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return adminReads.questions(q, topicId, status, difficulty, reportedOnly, sort, safePage(page), safeSize(size))
                .thenApply(ResponseEntity::ok);
    }

    @GetMapping("/questions/{questionId}")
    public CompletableFuture<ResponseEntity<StaffQuestionDetail>> question(@PathVariable String questionId) {
        return adminReads.question(questionId).thenApply(ResponseEntity::ok);
    }

    @GetMapping("/question-topics")
    public CompletableFuture<ResponseEntity<List<StaffTopicOption>>> topics() {
        return adminReads.topicOptions().thenApply(ResponseEntity::ok);
    }

    @GetMapping("/question-reports")
    public CompletableFuture<ResponseEntity<SearchResponse<EditorQuestion>>> reports(
            @RequestParam(defaultValue = "OPEN") ReportQueue status,
            @RequestParam(required = false) String topicId,
            @RequestParam(required = false) Boolean suspended,
            @RequestParam(defaultValue = "RECENT_REPORT") ReportSort sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return adminReads.reportedQuestions(status, topicId, suspended, sort, safePage(page), safeSize(size))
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
