package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.model.TopicCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/** Corps de {@code update-topic-category}. */
public record UpdateTopicCategoryRequest(@NotBlank String topicId, @NotNull TopicCategory category) {

    public TopicCommand.UpdateTopicCategoryCommand toCommand(Requester requester) {
        return new TopicCommand.UpdateTopicCategoryCommand(
                new TopicIdentifier(topicId),
                requester,
                category,
                Instant.now());
    }
}
