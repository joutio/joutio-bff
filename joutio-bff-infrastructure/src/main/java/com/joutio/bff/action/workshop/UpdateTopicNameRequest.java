package com.joutio.bff.action.workshop;

import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.TopicName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corps de {@code PUT /api/topics/{topicId}/names/{language}}. */
public record UpdateTopicNameRequest(@NotBlank @Size(max = TopicName.MAX_LENGTH) String name) {

    public TopicCommand.UpdateTopicNameCommand toCommand(TopicIdentifier topicId, Language language,
                                                         PlayerIdentifier requesterId) {
        return new TopicCommand.UpdateTopicNameCommand(topicId, requesterId, language, new TopicName(name));
    }
}
