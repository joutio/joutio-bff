package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.model.TopicUnpublishReason;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code unpublish-topic} : retrait demandé par l'auteur. */
public record UnpublishTopicRequest(@NotBlank String topicId) {

    public TopicCommand.UnpublishTopicCommand toCommand(Requester requester) {
        return new TopicCommand.UnpublishTopicCommand(
                new TopicIdentifier(topicId),
                requester,
                TopicUnpublishReason.AUTHOR_REQUEST,
                Instant.now());
    }
}
