package com.joutio.bff.action.topic;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.player.domain.command.PlayerTopicFollowCommand;
import com.joutio.player.domain.command.PlayerTopicFollowCommand.FollowTopicCommand;
import com.joutio.player.domain.command.PlayerTopicFollowCommand.UnfollowTopicCommand;
import com.joutio.player.domain.identifier.TopicIdentifier;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/me/followed-topics} — les sujets suivis du joueur connecté, idempotents. L'existence du sujet n'est pas
 * vérifiée : theme compte la popularité depuis les faits de player.
 */
@RestController
@RequestMapping("/api/me/followed-topics")
public class TopicFollowController {

    private final CommandGateway commands;

    public TopicFollowController(CommandGateway commands) {
        this.commands = commands;
    }

    @PutMapping("/{topicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> follow(@PathVariable String topicId, SessionPlayer player) {
        return send(FollowTopicCommand.of(player.playerId(), new TopicIdentifier(topicId)));
    }

    @DeleteMapping("/{topicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> unfollow(@PathVariable String topicId, SessionPlayer player) {
        return send(UnfollowTopicCommand.of(player.playerId(), new TopicIdentifier(topicId)));
    }

    private CompletableFuture<Void> send(PlayerTopicFollowCommand command) {
        return commands.send(command).thenAccept(_ -> {
        });
    }
}
