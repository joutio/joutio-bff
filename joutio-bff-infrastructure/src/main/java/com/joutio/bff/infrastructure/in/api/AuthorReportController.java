package com.joutio.bff.infrastructure.in.api;


import com.joutio.bff.application.QuestionReportService;

import org.springframework.web.bind.annotation.*;

import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/question-reports")
public class AuthorReportController {
    private final QuestionReportService service;

    public AuthorReportController(QuestionReportService service) {
        this.service = service;
    }

    /** Sujet et question d'un signalement (lien d'une notification) ; la file se lit dans {@code question-reports}. */
    @GetMapping("/{id}")
    public CompletableFuture<QuestionReportService.ReportDetail> detail(@PathVariable String id) {
        return service.reportLocation(id);
    }
}
