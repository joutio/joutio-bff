package com.joutio.bff.screen.profile;

import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.progression.domain.query.TopicProgress;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * Un sujet joué : ses duels, son XP et le palier de maîtrise atteint (jugé par progression).
 *
 * @param topic le sujet, {@code null} s'il n'existe plus
 */
public record PlayedTopicItem(@Nullable TopicItem topic, String topicId, int games, int xp, MasteryTier tier) {

    public static PlayedTopicItem of(TopicProgress progress, Map<String, TopicItem> topics) {
        String topicId = progress.topicId().value();
        return new PlayedTopicItem(topics.get(topicId), topicId, progress.games(), progress.xp().value(),
                progress.tier());
    }
}
