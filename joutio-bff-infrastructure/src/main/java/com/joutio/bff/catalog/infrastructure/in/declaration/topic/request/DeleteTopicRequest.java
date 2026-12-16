package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.Requester;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code delete-topic}. */
public record DeleteTopicRequest(@NotBlank String topicId) {

    public TopicCommand.DeleteTopicCommand toCommand(Requester requester) {
        return new TopicCommand.DeleteTopicCommand(
                new TopicIdentifier(topicId),
                requester,
                Instant.now());
    }
}
