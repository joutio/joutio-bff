package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.player.domain.command.PlayerTopicFollowCommand.UnfollowTopicCommand;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code unfollow-topic} : le sujet, suivi par le joueur connecté chez player. */
public record UnfollowTopicRequest(@NotBlank String topicId) {

    public UnfollowTopicCommand toCommand(String userId) {
        return UnfollowTopicCommand.of(
                new com.joutio.player.domain.identifier.PlayerIdentifier(userId),
                new com.joutio.player.domain.identifier.TopicIdentifier(topicId),
                Instant.now());
    }
}
