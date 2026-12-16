package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.player.domain.command.PlayerTopicFollowCommand.FollowTopicCommand;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code follow-topic} : le sujet, suivi par le joueur connecté chez player. */
public record FollowTopicRequest(@NotBlank String topicId) {

    public FollowTopicCommand toCommand(String userId) {
        return FollowTopicCommand.of(
                new com.joutio.player.domain.identifier.PlayerIdentifier(userId),
                new com.joutio.player.domain.identifier.TopicIdentifier(topicId),
                Instant.now());
    }
}
