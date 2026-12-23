package com.joutio.bff.screen.shared;

import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.theme.domain.model.TopicTitle;
import com.joutio.theme.domain.model.TopicTitleTier;
import com.joutio.theme.domain.model.TopicTitles;
import org.jspecify.annotations.Nullable;

/** Le titre saisi par un sujet pour un palier de maîtrise, tel que les écrans le montrent. */
public final class TopicTitleText {

    private TopicTitleText() {
    }

    /**
     * Le titre du palier dans la langue du lecteur, à défaut en français ; {@code null} sans titre saisi : le client
     * compose « palier · sujet ».
     */
    public static @Nullable String of(TopicTitles titles, MasteryTier tier, Language language) {
        TopicTitleTier titleTier = TopicTitleTier.valueOf(tier.name());
        TopicTitle title = titles.in(language).values().get(titleTier);
        if (title == null) {
            title = titles.in(Language.FR).values().get(titleTier);
        }
        return title == null ? null : title.value();
    }
}
