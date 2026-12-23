package com.joutio.bff.action.workshop;

import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.TopicTierTitles;
import com.joutio.theme.domain.model.TopicTitle;
import com.joutio.theme.domain.model.TopicTitleTier;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.EnumMap;
import java.util.Map;

/**
 * Corps de {@code PUT /api/topics/{topicId}/titles/{language}} : un libellé par palier ; un libellé vide est ignoré,
 * et le client compose alors « Palier · Sujet ».
 */
public record UpdateTopicTitlesRequest(@NotNull Map<TopicTitleTier, @Size(max = TopicTitle.MAX_LENGTH) String> titles) {

    public TopicCommand.UpdateTopicTitlesCommand toCommand(TopicIdentifier topicId, Language language,
                                                           PlayerIdentifier requesterId) {
        Map<TopicTitleTier, TopicTitle> tierTitles = new EnumMap<>(TopicTitleTier.class);
        titles.forEach((tier, title) -> {
            TopicTitle topicTitle = OptionalTextRules.of(title, TopicTitle::new);
            if (topicTitle != null) {
                tierTitles.put(tier, topicTitle);
            }
        });
        return new TopicCommand.UpdateTopicTitlesCommand(topicId, requesterId, language,
                new TopicTierTitles(tierTitles));
    }
}
