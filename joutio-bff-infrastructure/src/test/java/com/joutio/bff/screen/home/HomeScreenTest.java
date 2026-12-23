package com.joutio.bff.screen.home;

import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.progression.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.model.EloRating;
import com.joutio.progression.domain.model.GameScore;
import com.joutio.progression.domain.model.WinStreak;
import com.joutio.progression.domain.query.Activity;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.query.TopicCard;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.joutio.bff.screen.ScreenFixtures.card;
import static com.joutio.bff.screen.ScreenFixtures.profile;
import static org.assertj.core.api.Assertions.assertThat;

class HomeScreenTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("me");
    private static final Activity STREAK_OF_THREE = new Activity(PLAYER, 3, 5, null, 0, List.of());

    @Test
    void the_header_shows_pseudonym_premium_rating_and_streak_with_names_in_the_player_language() {
        TopicCard history = card("t1", TopicCategory.HISTORY, "Histoire", "History");

        HomeScreen home = HomeScreen.of(profile("me", "Ada", true), true, settings(Language.EN),
                rated(1_340), STREAK_OF_THREE, List.of(history), List.of());

        assertThat(home.pseudonym()).isEqualTo("Ada");
        assertThat(home.premium()).isTrue();
        assertThat(home.rating()).isEqualTo(1_340);
        assertThat(home.streak()).isEqualTo(3);
        assertThat(home.trending()).extracting(TopicItem::name).containsExactly("History");
    }

    @Test
    void before_any_rated_duel_and_before_the_profile_is_written_rating_and_pseudonym_are_absent() {
        HomeScreen home = HomeScreen.of(null, false, settings(Language.FR), DuelProgress.initial(PLAYER),
                STREAK_OF_THREE, List.of(), List.of());

        assertThat(home.pseudonym()).isNull();
        assertThat(home.rating()).isNull();
    }

    private static PlayerSettings settings(Language language) {
        return new PlayerSettings(new com.joutio.player.domain.identifier.PlayerIdentifier("me"), language, false, 0);
    }

    private static DuelProgress rated(int rating) {
        return new DuelProgress(PLAYER, new EloRating(rating), new EloRating(rating), 4, 2, 0, 2, WinStreak.none(),
                GameScore.none(), 4);
    }
}
