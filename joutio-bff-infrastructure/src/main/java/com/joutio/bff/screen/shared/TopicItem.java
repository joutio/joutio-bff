package com.joutio.bff.screen.shared;

import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicName;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicCard;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Un sujet tel qu'un écran le montre, son nom dans la langue du joueur (repli sur le français).
 */
public record TopicItem(String topicId,
                        String name,
                        TopicCategory category,
                        @Nullable String bannerUrl,
                        @Nullable String pictogramUrl,
                        boolean official) {

    public static TopicItem of(TopicCard card, Language language) {
        TopicName name = card.names().in(language);
        if (name == null) {
            name = card.names().french();
        }
        return new TopicItem(
                card.topicId().value(),
                name.value(),
                card.category(),
                urlOf(card.bannerUrl()),
                urlOf(card.pictogramUrl()),
                card.official());
    }

    /** Le sujet tel que theme le tient (brouillon compris : l'atelier). */
    public static TopicItem of(Topic topic, Language language) {
        TopicName name = topic.names().in(language);
        if (name == null) {
            name = topic.names().french();
        }
        return new TopicItem(
                topic.topicId().value(),
                name.value(),
                topic.category(),
                urlOf(topic.bannerUrl()),
                urlOf(topic.pictogramUrl()),
                topic.official());
    }

    /** Ces cartes, dans leur ordre. */
    public static List<TopicItem> of(List<TopicCard> cards, Language language) {
        return cards.stream().map(card -> of(card, language)).toList();
    }

    /** Ces cartes, par identifiant de sujet. */
    public static Map<String, TopicItem> byId(Collection<TopicCard> cards, Language language) {
        return cards.stream()
                .map(card -> of(card, language))
                .collect(Collectors.toUnmodifiableMap(TopicItem::topicId, Function.identity()));
    }

    private static @Nullable String urlOf(@Nullable MediaUrl url) {
        if (url == null) {
            return null;
        }
        return url.value();
    }
}
