package com.joutio.bff.action.workshop;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicDescription;
import com.joutio.theme.domain.model.TopicDescriptions;
import com.joutio.theme.domain.model.TopicName;
import com.joutio.theme.domain.model.TopicNames;
import com.joutio.theme.domain.model.TopicTitles;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.EnumMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Corps de {@code POST /api/topics} : un sujet brouillon du joueur connecté. Les noms sont localisés (français exigé
 * par theme) ; la description, en français, et la bannière sont facultatives (le pictogramme se pose ensuite).
 */
public record CreateTopicRequest(@NotEmpty Map<Language, @NotBlank @Size(max = TopicName.MAX_LENGTH) String> names,
                                 @Nullable @Size(max = TopicDescription.MAX_LENGTH) String description,
                                 @NotNull TopicCategory category,
                                 @Nullable @Size(max = MediaUrl.MAX_LENGTH) String bannerUrl) {

    /** Un administrateur crée un sujet « Officiel » ; theme le refuse à qui n'est pas staff. */
    public TopicCommand.CreateTopicCommand toCommand(TopicIdentifier topicId, SessionPlayer creator) {
        Map<Language, TopicName> topicNames = new EnumMap<>(Language.class);
        names.forEach((language, name) -> topicNames.put(language, new TopicName(name)));
        TopicDescription french = OptionalTextRules.of(description, TopicDescription::new);
        TopicDescriptions descriptions = TopicDescriptions.NONE;
        if (french != null) {
            descriptions = new TopicDescriptions(Map.of(Language.FR, french));
        }
        return new TopicCommand.CreateTopicCommand(
                topicId,
                new PlayerIdentifier(creator.userId().value()),
                new TopicNames(topicNames),
                descriptions,
                category,
                OptionalTextRules.of(bannerUrl, MediaUrl::new),
                null,
                TopicTitles.NONE,
                creator.admin());
    }
}
