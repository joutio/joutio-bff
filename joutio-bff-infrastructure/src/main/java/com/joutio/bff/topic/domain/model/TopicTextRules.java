package com.joutio.bff.topic.domain.model;

import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.model.TopicDescription;
import com.joutio.theme.domain.model.TopicDescriptions;
import com.joutio.theme.domain.model.TopicName;
import com.joutio.theme.domain.model.TopicNames;
import com.joutio.theme.domain.model.TopicTierTitles;
import com.joutio.theme.domain.model.TopicTitle;
import com.joutio.theme.domain.model.TopicTitleTier;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/** Les textes saisis d'un sujet : noms localisés, description d'un brouillon, libellés des titres par palier. */
public final class TopicTextRules {

    private TopicTextRules() {
    }

    /** Les noms par langue. */
    public static TopicNames names(Map<Language, String> names) {
        Map<Language, TopicName> topicNames = new EnumMap<>(Language.class);
        names.forEach((language, name) -> topicNames.put(language, new TopicName(name)));
        return new TopicNames(topicNames);
    }

    /** La description française d'un brouillon ; absente ou vide, aucune. */
    public static TopicDescriptions frenchDescription(@Nullable String description) {
        TopicDescription french = OptionalTextRules.of(description, TopicDescription::new);
        if (french == null) {
            return TopicDescriptions.NONE;
        }
        return new TopicDescriptions(Map.of(Language.FR, french));
    }

    /** Les libellés par palier ; un libellé absent ou vide est ignoré. */
    public static TopicTierTitles tierTitles(Map<TopicTitleTier, String> titles) {
        Map<TopicTitleTier, TopicTitle> tierTitles = new EnumMap<>(TopicTitleTier.class);
        titles.forEach((tier, title) -> {
            TopicTitle topicTitle = OptionalTextRules.of(title, TopicTitle::new);
            if (topicTitle != null) {
                tierTitles.put(tier, topicTitle);
            }
        });
        return new TopicTierTitles(tierTitles);
    }
}
