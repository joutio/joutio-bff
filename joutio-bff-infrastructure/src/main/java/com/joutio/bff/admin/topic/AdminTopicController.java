package com.joutio.bff.admin.topic;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** Les sujets dans la console : « Officiel », fermeture et réouverture, au nom de l'administrateur connecté. */
@RestController
@PreAuthorize("hasRole('ADMIN')")
public class AdminTopicController {

    private final CommandGateway commands;

    public AdminTopicController(CommandGateway commands) {
        this.commands = commands;
    }

    @PutMapping("/api/admin/topics/{topicId}/official")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> official(@PathVariable String topicId, SessionPlayer admin) {
        return send(new TopicCommand.UpdateTopicOfficialCommand(new TopicIdentifier(topicId), adminOf(admin), true));
    }

    @DeleteMapping("/api/admin/topics/{topicId}/official")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> unofficial(@PathVariable String topicId, SessionPlayer admin) {
        return send(new TopicCommand.UpdateTopicOfficialCommand(new TopicIdentifier(topicId), adminOf(admin), false));
    }

    @PutMapping("/api/admin/topics/{topicId}/closure")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> close(@PathVariable String topicId, @Valid @RequestBody CloseTopicRequest request,
                                         SessionPlayer admin) {
        return send(request.toCommand(new TopicIdentifier(topicId), adminOf(admin)));
    }

    @DeleteMapping("/api/admin/topics/{topicId}/closure")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> reopen(@PathVariable String topicId, SessionPlayer admin) {
        return send(new TopicCommand.ReopenTopicCommand(new TopicIdentifier(topicId), adminOf(admin)));
    }

    private CompletableFuture<Void> send(TopicCommand command) {
        return commands.send(command).thenAccept(_ -> {
        });
    }

    /** L'administrateur connecté, tel que theme le nomme. */
    private static PlayerIdentifier adminOf(SessionPlayer admin) {
        return new PlayerIdentifier(admin.userId().value());
    }
}
