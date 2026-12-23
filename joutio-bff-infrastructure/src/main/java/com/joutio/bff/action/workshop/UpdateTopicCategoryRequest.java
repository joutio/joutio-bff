package com.joutio.bff.action.workshop;

import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.TopicCategory;
import jakarta.validation.constraints.NotNull;

/** Corps de {@code PUT /api/topics/{topicId}/category}. */
public record UpdateTopicCategoryRequest(@NotNull TopicCategory category) {

    public TopicCommand.UpdateTopicCategoryCommand toCommand(TopicIdentifier topicId, PlayerIdentifier requesterId) {
        return new TopicCommand.UpdateTopicCategoryCommand(topicId, requesterId, category);
    }
}
