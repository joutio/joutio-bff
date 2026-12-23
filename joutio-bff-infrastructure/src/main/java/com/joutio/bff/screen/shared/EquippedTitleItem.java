package com.joutio.bff.screen.shared;

import com.joutio.player.domain.model.EquippedTitle;
import com.joutio.progression.domain.model.MasteryTier;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * Le titre porté par un joueur : un palier dans un sujet ; le client compose « palier · sujet ».
 *
 * @param topic le sujet, {@code null} s'il n'existe plus
 * @param tier  le palier de maîtrise (player garde le nom du palier de progression)
 */
public record EquippedTitleItem(@Nullable TopicItem topic, String topicId, MasteryTier tier) {

    public static @Nullable EquippedTitleItem of(@Nullable EquippedTitle title, Map<String, TopicItem> topics) {
        if (title == null) {
            return null;
        }
        String topicId = title.topicId().value();
        return new EquippedTitleItem(topics.get(topicId), topicId, MasteryTier.valueOf(title.tier().value()));
    }
}
