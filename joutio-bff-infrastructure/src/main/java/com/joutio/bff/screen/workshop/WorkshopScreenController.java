package com.joutio.bff.screen.workshop;

import com.joutio.bff.account.domain.model.SessionPlayer;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** Les écrans de l'atelier, relus à l'ouverture et aux signaux {@code WORKSHOP} et {@code ACCOUNT}. */
@RestController
public class WorkshopScreenController {

    private final WorkshopService workshop;
    private final WorkshopQuestionsService questions;
    private final QuestionReportsService reports;

    public WorkshopScreenController(WorkshopService workshop, WorkshopQuestionsService questions,
                                    QuestionReportsService reports) {
        this.workshop = workshop;
        this.questions = questions;
        this.reports = reports;
    }

    @GetMapping("/api/screens/workshop")
    public CompletableFuture<WorkshopScreen> workshop(@Valid WorkshopScreenRequest request, SessionPlayer player) {
        return workshop.screen(player.userId(), request);
    }

    @GetMapping("/api/screens/workshop/new")
    public CompletableFuture<NewTopicScreen> newTopic(@Valid NewTopicScreenRequest request, SessionPlayer player) {
        return workshop.newTopic(player.userId(), request);
    }

    @GetMapping("/api/screens/workshop/{topicId}")
    public CompletableFuture<WorkshopTopicScreen> topic(@PathVariable String topicId, SessionPlayer player) {
        return workshop.topic(player.userId(), topicId);
    }

    @GetMapping("/api/screens/workshop/{topicId}/team")
    public CompletableFuture<TeamScreen> team(@PathVariable String topicId, SessionPlayer player) {
        return workshop.team(player.userId(), topicId);
    }

    @GetMapping("/api/screens/workshop/{topicId}/team/candidates")
    public CompletableFuture<TeamCandidatesScreen> candidates(@PathVariable String topicId,
                                                              @Valid TeamCandidatesScreenRequest request,
                                                              SessionPlayer player) {
        return workshop.candidates(player.userId(), topicId, request);
    }

    @GetMapping("/api/screens/workshop/{topicId}/questions")
    public CompletableFuture<WorkshopQuestionsScreen> questions(@PathVariable String topicId,
                                                                @Valid WorkshopQuestionsScreenRequest request,
                                                                SessionPlayer player) {
        return questions.questions(player.userId(), topicId, request);
    }

    @GetMapping("/api/screens/workshop/{topicId}/questions/{questionId}")
    public CompletableFuture<QuestionEditorScreen> editor(@PathVariable String topicId,
                                                          @PathVariable String questionId,
                                                          SessionPlayer player) {
        return questions.editor(player.userId(), topicId, questionId);
    }

    @GetMapping("/api/screens/workshop/{topicId}/moderation")
    public CompletableFuture<ModerationScreen> moderation(@PathVariable String topicId,
                                                          @Valid ModerationScreenRequest request,
                                                          SessionPlayer player) {
        return questions.moderation(player.userId(), topicId, request);
    }

    @GetMapping("/api/screens/workshop/{topicId}/questions/{questionId}/reports")
    public CompletableFuture<QuestionReportsScreen> questionReports(@PathVariable String topicId,
                                                                    @PathVariable String questionId,
                                                                    SessionPlayer player) {
        return reports.screen(player.userId(), topicId, questionId);
    }

    @GetMapping("/api/screens/workshop/reports/{reportId}")
    public CompletableFuture<QuestionReportsScreen> report(@PathVariable String reportId, SessionPlayer player) {
        return reports.report(player.userId(), reportId);
    }
}
