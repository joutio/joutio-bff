package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.Requester;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code remove-topic-member}. */
public record RemoveTopicMemberRequest(@NotBlank String topicId, @NotBlank String userId) {

    public TopicCommand.RemoveTopicMemberCommand toCommand(Requester requester) {
        return new TopicCommand.RemoveTopicMemberCommand(
                new TopicIdentifier(topicId),
                requester,
                new PlayerIdentifier(userId),
                Instant.now());
    }
}
