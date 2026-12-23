package com.joutio.bff.screen.profile;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.joutio.bff.screen.ScreenFixtures.topicProgress;
import static org.assertj.core.api.Assertions.assertThat;

/** Le donut montre les sujets les plus joués, et réunit les parties de tous les autres. */
class TopicsDonutTest {

    @Test
    void the_other_topics_gather_the_games_outside_the_segments() {
        TopicsDonut donut = TopicsDonut.of(
                List.of(topicProgress("me", "t1", 900, 12), topicProgress("me", "t2", 300, 5)), 20, Map.of());

        assertThat(donut.segments()).extracting(TopicsDonut.Segment::topicId).containsExactly("t1", "t2");
        assertThat(donut.otherGames()).isEqualTo(3);
    }

    @Test
    void a_topic_that_no_longer_exists_keeps_its_segment_without_a_name() {
        TopicsDonut donut = TopicsDonut.of(List.of(topicProgress("me", "gone", 100, 2)), 2, Map.of());

        assertThat(donut.segments().getFirst().topic()).isNull();
        assertThat(donut.otherGames()).isZero();
    }
}
