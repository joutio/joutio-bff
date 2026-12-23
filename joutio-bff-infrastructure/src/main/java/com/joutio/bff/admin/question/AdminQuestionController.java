package com.joutio.bff.admin.question;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.query.QuestionReportStats;
import com.joutio.theme.domain.query.StaffTopicOption;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Les questions dans la console : lectures composées et suspension manuelle, au nom de l'administrateur connecté. */
@RestController
@PreAuthorize("hasRole('ADMIN')")
public class AdminQuestionController {

    private final AdminQuestionService questions;
    private final CommandGateway commands;

    public AdminQuestionController(AdminQuestionService questions, CommandGateway commands) {
        this.questions = questions;
        this.commands = commands;
    }

    @GetMapping("/api/admin/questions")
    public CompletableFuture<SearchResponse<AdminQuestionRow>> questions(@Valid AdminQuestionsScreenRequest request) {
        return questions.questions(request);
    }

    @GetMapping("/api/admin/questions/{questionId}")
    public CompletableFuture<AdminQuestionDossier> dossier(@PathVariable String questionId) {
        return questions.dossier(questionId);
    }

    @GetMapping("/api/admin/question-reports")
    public CompletableFuture<SearchResponse<AdminQuestionRow>> reports(@Valid AdminQuestionReportsScreenRequest request) {
        return questions.reports(request);
    }

    @GetMapping("/api/admin/question-reports/stats")
    public CompletableFuture<QuestionReportStats> stats() {
        return questions.stats();
    }

    @GetMapping("/api/admin/topics")
    public CompletableFuture<List<StaffTopicOption>> topics() {
        return questions.topics();
    }

    @PutMapping("/api/admin/questions/{questionId}/suspension")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> suspend(@PathVariable String questionId,
                                           @Valid @RequestBody SuspendQuestionRequest request, SessionPlayer admin) {
        return commands.send(request.toCommand(new QuestionIdentifier(questionId),
                new PlayerIdentifier(admin.userId().value()))).thenAccept(_ -> {
        });
    }
}
