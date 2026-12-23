package com.joutio.bff.screen.profile;

import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.progression.domain.query.TopicProgress;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Le donut des sujets joués : les sujets les plus joués, chacun avec ses parties, et les parties de tous les autres
 * sujets réunies.
 *
 * @param otherGames parties des sujets hors des segments
 */
public record TopicsDonut(List<Segment> segments, int otherGames) {

    /** Sujets montrés en segments, au plus ; les autres sont réunis. */
    public static final int SEGMENTS = 5;

    public TopicsDonut {
        segments = List.copyOf(segments);
    }

    /**
     * Un sujet du donut.
     *
     * @param topic le sujet, {@code null} s'il n'existe plus
     */
    public record Segment(@Nullable TopicItem topic, String topicId, int games) {
    }

    /** Les sujets les plus joués, sur {@code totalGames} parties humaines du joueur. */
    public static TopicsDonut of(List<TopicProgress> mostPlayed, int totalGames, Map<String, TopicItem> topics) {
        List<Segment> segments = mostPlayed.stream()
                .map(progress -> new Segment(topics.get(progress.topicId().value()), progress.topicId().value(),
                        progress.games()))
                .toList();
        int shown = segments.stream().mapToInt(Segment::games).sum();
        return new TopicsDonut(segments, Math.max(0, totalGames - shown));
    }
}
