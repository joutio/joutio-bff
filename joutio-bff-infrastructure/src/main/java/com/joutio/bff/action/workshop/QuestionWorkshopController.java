package com.joutio.bff.action.workshop;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.command.QuestionReportCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/questions} — une question de l'atelier, au nom du joueur connecté : création dans un sujet, un champ par
 * ressource, modération (approbation, rejet, réintégration, archive) et signalements. Theme juge les droits (auteur,
 * gestionnaire, gel, statut) : les écrans servent les mêmes règles ({@code actions}).
 */
@RestController
public class QuestionWorkshopController {

    private final CommandGateway commands;

    public QuestionWorkshopController(CommandGateway commands) {
        this.commands = commands;
    }

    /** Crée une question dans le sujet ; {@code Location} désigne son éditeur. */
    @PostMapping("/api/topics/{topicId}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    public CompletableFuture<ResponseEntity<QuestionCreated>> create(@PathVariable String topicId,
                                                                     @Valid @RequestBody CreateQuestionRequest request,
                                                                     SessionPlayer player) {
        QuestionIdentifier questionId = new QuestionIdentifier(UUID.randomUUID().toString());
        return send(request.toCommand(questionId, new TopicIdentifier(topicId), playerOf(player)))
                .thenApply(_ -> ResponseEntity
                        .created(URI.create("/api/screens/workshop/" + topicId + "/questions/" + questionId.value()))
                        .body(QuestionCreated.of(questionId)));
    }

    @PutMapping("/api/questions/{questionId}/contents/{language}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> content(@PathVariable String questionId, @PathVariable Language language,
                                           @Valid @RequestBody UpdateQuestionContentRequest request,
                                           SessionPlayer player) {
        return send(request.toCommand(new QuestionIdentifier(questionId), language, playerOf(player)));
    }

    @PutMapping("/api/questions/{questionId}/correct-answer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> correctAnswer(@PathVariable String questionId,
                                                 @Valid @RequestBody UpdateQuestionCorrectAnswerRequest request,
                                                 SessionPlayer player) {
        return send(request.toCommand(new QuestionIdentifier(questionId), playerOf(player)));
    }

    @PutMapping("/api/questions/{questionId}/image")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> image(@PathVariable String questionId,
                                         @Valid @RequestBody UpdateQuestionImageRequest request, SessionPlayer player) {
        return send(request.toCommand(new QuestionIdentifier(questionId), playerOf(player)));
    }

    @DeleteMapping("/api/questions/{questionId}/image")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> clearImage(@PathVariable String questionId, SessionPlayer player) {
        return send(new QuestionCommand.UpdateQuestionImageCommand(new QuestionIdentifier(questionId),
                playerOf(player), null));
    }

    @PutMapping("/api/questions/{questionId}/approval")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> approve(@PathVariable String questionId, SessionPlayer player) {
        return send(new QuestionCommand.ApproveQuestionCommand(new QuestionIdentifier(questionId), playerOf(player)));
    }

    @PutMapping("/api/questions/{questionId}/rejection")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> reject(@PathVariable String questionId,
                                          @Valid @RequestBody RejectQuestionRequest request, SessionPlayer player) {
        return send(request.toCommand(new QuestionIdentifier(questionId), playerOf(player)));
    }

    /** L'auteur soumet de nouveau sa question rejetée. */
    @PutMapping("/api/questions/{questionId}/resubmission")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> resubmit(@PathVariable String questionId, SessionPlayer player) {
        return send(new QuestionCommand.ResubmitQuestionCommand(new QuestionIdentifier(questionId), playerOf(player)));
    }

    /** Réintègre une question suspendue. */
    @PutMapping("/api/questions/{questionId}/reinstatement")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> reinstate(@PathVariable String questionId,
                                             @Valid @RequestBody ReinstateQuestionRequest request,
                                             SessionPlayer player) {
        return send(request.toCommand(new QuestionIdentifier(questionId), playerOf(player)));
    }

    @PutMapping("/api/questions/{questionId}/archive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> archive(@PathVariable String questionId,
                                           @Valid @RequestBody ArchiveQuestionRequest request, SessionPlayer player) {
        return send(request.toCommand(new QuestionIdentifier(questionId), playerOf(player)));
    }

    /** Restaure une question archivée. */
    @DeleteMapping("/api/questions/{questionId}/archive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> restore(@PathVariable String questionId, SessionPlayer player) {
        return send(new QuestionCommand.RestoreQuestionCommand(new QuestionIdentifier(questionId), playerOf(player),
                null));
    }

    @DeleteMapping("/api/questions/{questionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> delete(@PathVariable String questionId, SessionPlayer player) {
        return send(new QuestionCommand.DeleteQuestionCommand(new QuestionIdentifier(questionId), playerOf(player)));
    }

    /** Signale une question jouée, depuis la revue d'une partie terminée. */
    @PostMapping("/api/questions/{questionId}/reports")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> report(@PathVariable String questionId,
                                          @Valid @RequestBody ReportQuestionRequest request, SessionPlayer player) {
        return send(request.toCommand(new QuestionIdentifier(questionId), playerOf(player)));
    }

    /** Clôt tous les signalements ouverts de la question : un fait par signalement. */
    @PutMapping("/api/questions/{questionId}/reports/closure")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> closeReports(@PathVariable String questionId,
                                                @Valid @RequestBody CloseOpenQuestionReportsRequest request,
                                                SessionPlayer player) {
        return send(request.toCommand(new QuestionIdentifier(questionId), playerOf(player)));
    }

    private CompletableFuture<Void> send(QuestionCommand command) {
        return commands.send(command).thenAccept(_ -> {
        });
    }

    private CompletableFuture<Void> send(QuestionReportCommand command) {
        return commands.send(command).thenAccept(_ -> {
        });
    }

    /** Le joueur connecté, tel que theme le nomme. */
    private static PlayerIdentifier playerOf(SessionPlayer player) {
        return new PlayerIdentifier(player.userId().value());
    }
}
