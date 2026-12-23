package com.joutio.bff.action.workshop;

import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corps de {@code PUT /api/topics/{topicId}/pictogram} ; l'effacer est {@code DELETE}. */
public record UpdateTopicPictogramRequest(@NotBlank @Size(max = MediaUrl.MAX_LENGTH) String url) {

    public TopicCommand.UpdateTopicPictogramCommand toCommand(TopicIdentifier topicId, PlayerIdentifier requesterId) {
        return new TopicCommand.UpdateTopicPictogramCommand(topicId, requesterId, new MediaUrl(url));
    }
}
