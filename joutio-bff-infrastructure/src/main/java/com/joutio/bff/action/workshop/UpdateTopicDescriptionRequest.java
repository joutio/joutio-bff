package com.joutio.bff.action.workshop;

import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.TopicDescription;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corps de {@code PUT /api/topics/{topicId}/descriptions/{language}} ; l'effacer est {@code DELETE}. */
public record UpdateTopicDescriptionRequest(@NotBlank @Size(max = TopicDescription.MAX_LENGTH) String description) {

    public TopicCommand.UpdateTopicDescriptionCommand toCommand(TopicIdentifier topicId, Language language,
                                                                PlayerIdentifier requesterId) {
        return new TopicCommand.UpdateTopicDescriptionCommand(topicId, requesterId, language,
                new TopicDescription(description));
    }
}
