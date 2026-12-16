package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.bff.topic.domain.model.MediaUrlRules;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.Requester;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Corps de {@code update-topic-pictogram} : {@code url} absente ou vide efface l'image. */
public record UpdateTopicPictogramRequest(@NotBlank String topicId, @Nullable @Size(max = MediaUrl.MAX_LENGTH) String url) {

    public TopicCommand.UpdateTopicPictogramCommand toCommand(Requester requester) {
        return new TopicCommand.UpdateTopicPictogramCommand(
                new TopicIdentifier(topicId),
                requester,
                MediaUrlRules.of(url),
                Instant.now());
    }
}
