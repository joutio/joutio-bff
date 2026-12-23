package com.joutio.bff.screen.shared;

import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.progression.domain.query.TitleUnlock;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Map;

/**
 * Un titre débloqué : un palier de maîtrise atteint dans un sujet, daté. Le client compose le libellé (palier traduit et
 * nom du sujet).
 *
 * @param topic le sujet, {@code null} s'il n'existe plus
 */
public record TitleItem(@Nullable TopicItem topic, String topicId, MasteryTier tier, Instant unlockedAt) {

    public static TitleItem of(TitleUnlock unlock, Map<String, TopicItem> topics) {
        String topicId = unlock.topicId().value();
        return new TitleItem(topics.get(topicId), topicId, unlock.tier(), unlock.unlockedAt());
    }
}
