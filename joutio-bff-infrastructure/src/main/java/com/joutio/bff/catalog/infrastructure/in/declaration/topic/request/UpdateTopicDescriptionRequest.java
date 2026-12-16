package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.model.TopicDescription;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Corps de {@code update-topic-description} : {@code description} absente ou vide retire celle de cette langue. */
public record UpdateTopicDescriptionRequest(@NotBlank String topicId,
                                            @NotNull Language language,
                                            @Nullable @Size(max = TopicDescription.MAX_LENGTH) String description) {

    public TopicCommand.UpdateTopicDescriptionCommand toCommand(Requester requester) {
        return new TopicCommand.UpdateTopicDescriptionCommand(
                new TopicIdentifier(topicId),
                requester,
                language,
                OptionalTextRules.of(description, TopicDescription::new),
                Instant.now());
    }
}
