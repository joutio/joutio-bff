package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.topic.domain.command.AuthorCommand.CreateTopicCommand;
import com.joutio.bff.topic.domain.model.MediaUrlRules;
import com.joutio.bff.topic.domain.model.TopicTextRules;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicDescription;
import com.joutio.theme.domain.model.TopicName;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Map;

/**
 * Corps de {@code create-topic} : un sujet brouillon du joueur connecté. Les noms sont localisés (FR obligatoire,
 * EN optionnel) ; la vignette est une URL externe optionnelle (le pictogramme se pose ensuite, dans l'atelier).
 */
public record CreateTopicRequest(
        @NotEmpty Map<Language, @Size(max = TopicName.MAX_LENGTH) String> names,
        @Nullable @Size(max = TopicDescription.MAX_LENGTH) String description,
        @NotNull TopicCategory category,
        @Nullable @Size(max = MediaUrl.MAX_LENGTH)
        @Pattern(regexp = "^https?://.+", message = "doit être une URL http(s)") String imageUrl
) {

    public CreateTopicCommand toCommand(SessionPlayer author, Instant at) {
        return new CreateTopicCommand(
                author,
                TopicTextRules.names(names),
                TopicTextRules.frenchDescription(description),
                category,
                MediaUrlRules.of(imageUrl),
                at);
    }
}
