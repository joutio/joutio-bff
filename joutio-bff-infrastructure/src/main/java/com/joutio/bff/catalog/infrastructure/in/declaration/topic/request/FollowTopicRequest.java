package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.player.domain.command.PlayerTopicFollowCommand.FollowTopicCommand;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code follow-topic} : le sujet, suivi par le joueur connecté chez player. */
public record FollowTopicRequest(@NotBlank String topicId) {

    public FollowTopicCommand toCommand(SessionPlayer player) {
        return FollowTopicCommand.of(
                new com.joutio.player.domain.identifier.PlayerIdentifier(player.userId().value()),
                new com.joutio.player.domain.identifier.TopicIdentifier(topicId),
                Instant.now());
    }
}
