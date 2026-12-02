package com.joutio.bff.infrastructure.in.api.request;

import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicRules;
import org.jspecify.annotations.Nullable;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Map;

/**
 * Corps de {@code create-topic} : un sujet brouillon du joueur connecté. Les noms sont localisés (FR obligatoire,
 * EN optionnel) ; la vignette est une URL externe optionnelle (le pictogramme se pose ensuite, dans l'atelier).
 */
public record CreateTopicRequest(
        @NotEmpty Map<Language, @Size(max = TopicRules.MAX_NAME_LENGTH) String> names,
        @Nullable @Size(max = TopicRules.MAX_DESCRIPTION_LENGTH) String description,
        @NotNull TopicCategory category,
        @Nullable @Size(max = TopicRules.MAX_IMAGE_URL_LENGTH)
        @Pattern(regexp = "^https?://.+", message = "doit être une URL http(s)") String imageUrl
) {
}
