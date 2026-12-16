package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.model.TopicName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** Corps de {@code update-topic-name} : le nom du sujet dans une langue. */
public record UpdateTopicNameRequest(@NotBlank String topicId,
                                     @NotNull Language language,
                                     @NotBlank @Size(max = TopicName.MAX_LENGTH) String name) {

    public TopicCommand.UpdateTopicNameCommand toCommand(Requester requester) {
        return new TopicCommand.UpdateTopicNameCommand(
                new TopicIdentifier(topicId),
                requester,
                language,
                new TopicName(name),
                Instant.now());
    }
}
