package com.joutio.bff.screen.profile;

import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerPopularity;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.joutio.bff.screen.ScreenFixtures.activity;
import static com.joutio.bff.screen.ScreenFixtures.badges;
import static com.joutio.bff.screen.ScreenFixtures.duel;
import static com.joutio.bff.screen.ScreenFixtures.profile;
import static org.assertj.core.api.Assertions.assertThat;

/** L'identité et les compteurs de Mon profil, tirés des lectures de player et de progression. */
class ProfileScreenTest {

    private static final TopicsDonut NO_TOPICS = TopicsDonut.of(List.of(), 0, Map.of());

    @Test
    void the_rating_is_absent_before_the_first_rated_duel_and_games_count_every_duel() {
        ProfileScreen screen = ProfileScreen.of(profile("me", "Mel", false), null, duel("me", 200, 200, 0, 1, 1, 2),
                new PlayerPopularity(new PlayerIdentifier("me"), 3, 4, 0), activity("me", 2, 5), NO_TOPICS,
                badges(2, false), List.of(), List.of());

        assertThat(screen.rating()).isNull();
        assertThat(screen.games()).isEqualTo(4);
        assertThat(screen.followers()).isEqualTo(3);
        assertThat(screen.following()).isEqualTo(4);
        assertThat(screen.statistics().currentStreak()).isEqualTo(2);
    }

    @Test
    void a_rated_player_shows_his_rating() {
        ProfileScreen screen = ProfileScreen.of(profile("me", "Mel", false), null, duel("me", 240, 260, 3, 2, 0, 1),
                PlayerPopularity.none(new PlayerIdentifier("me")), activity("me", 0, 0), NO_TOPICS,
                badges(0, false), List.of(), List.of());

        assertThat(screen.rating()).isEqualTo(240);
        assertThat(screen.peakRating()).isEqualTo(260);
    }

    @Test
    void a_profile_not_yet_written_has_no_identity() {
        ProfileScreen screen = ProfileScreen.of(null, null, duel("me", 200, 200, 0, 0, 0, 0),
                PlayerPopularity.none(new PlayerIdentifier("me")), activity("me", 0, 0), NO_TOPICS,
                badges(0, false), List.of(), List.of());

        assertThat(screen.player()).isNull();
        assertThat(screen.bio()).isNull();
    }
}
