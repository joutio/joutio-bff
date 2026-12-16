package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.bff.topic.domain.model.TopicTextRules;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.model.TopicTitle;
import com.joutio.theme.domain.model.TopicTitleTier;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.Map;

/** Corps de {@code update-topic-titles} : libellés par palier dans une langue ; vide, le repli « Palier · Sujet ». */
public record UpdateTopicTitlesRequest(@NotBlank String topicId,
                                       @NotNull Language language,
                                       @NotNull Map<TopicTitleTier, @Size(max = TopicTitle.MAX_LENGTH) String> titles) {

    /** Un libellé vide est ignoré ({@link TopicTextRules}). */
    public TopicCommand.UpdateTopicTitlesCommand toCommand(Requester requester) {
        return new TopicCommand.UpdateTopicTitlesCommand(
                new TopicIdentifier(topicId),
                requester,
                language,
                TopicTextRules.tierTitles(titles),
                Instant.now());
    }
}
