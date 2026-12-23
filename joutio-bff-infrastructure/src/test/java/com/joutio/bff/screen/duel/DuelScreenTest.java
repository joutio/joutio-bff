package com.joutio.bff.screen.duel;

import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.bff.screen.shared.DuelPlayer;
import com.joutio.bff.screen.shared.DuelPlayerCard;
import com.joutio.bff.screen.shared.EquippedTitleItem;
import com.joutio.bff.screen.shared.GameSeats;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.game.domain.model.MediaUrl;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.game.domain.model.RoundStatus;
import com.joutio.game.domain.query.Game;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.identifier.TopicIdentifier;
import com.joutio.player.domain.model.EquippedTitle;
import com.joutio.player.domain.model.TitleTier;
import com.joutio.theme.domain.model.TopicCategory;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.joutio.bff.screen.GameFixtures.game;
import static com.joutio.bff.screen.GameFixtures.round;
import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.card;
import static com.joutio.bff.screen.ScreenFixtures.duel;
import static com.joutio.bff.screen.ScreenFixtures.profile;
import static org.assertj.core.api.Assertions.assertThat;

/** L'arène présente les deux joueurs avec leurs titres et donne d'emblée les images de ses questions, dans l'ordre. */
class DuelScreenTest {

    private static final TopicItem TOPIC = TopicItem.of(card("t1", TopicCategory.HISTORY, "Histoire", null), Language.FR);

    @Test
    void the_versus_shows_the_title_each_player_wears() {
        TopicItem cinema = TopicItem.of(card("t9", TopicCategory.MOVIES, "Cinéma", null), Language.FR);
        Map<String, DuelPlayer> players = Map.of(
                "me", human("me", "Mel", new EquippedTitle(new TopicIdentifier("t9"), new TitleTier("OR"))),
                "ada", human("ada", "Ada", null));

        DuelScreen screen = screenOf(game("g1", GameStatus.IN_PROGRESS), players, Map.of("t9", cinema));

        assertThat(screen.myTitle()).isEqualTo(new EquippedTitleItem(cinema, "t9", MasteryTier.OR));
        assertThat(screen.opponentTitle()).isNull();
        assertThat(DuelScreen.titleTopicIds(players.values())).containsExactly("t9");
    }

    @Test
    void an_opponent_whose_profile_is_gone_has_neither_card_nor_title() {
        DuelScreen screen = screenOf(game("g1", GameStatus.IN_PROGRESS), Map.of("me", human("me", "Mel", null)), Map.of());

        assertThat(screen.opponent()).isNull();
        assertThat(screen.opponentTitle()).isNull();
    }

    @Test
    void the_question_images_come_in_round_order_without_the_rounds_that_have_none() {
        Game game = game("g1", GameStatus.IN_PROGRESS, "ada", PlayerType.HUMAN, 0, 0, List.of(
                round(3, RoundStatus.CREATED).toBuilder().imageUrl(new MediaUrl("https://cdn/3.webp")).build(),
                round(1, RoundStatus.CREATED).toBuilder().imageUrl(new MediaUrl("https://cdn/1.webp")).build(),
                round(2, RoundStatus.CREATED)));

        DuelScreen screen = screenOf(game, Map.of("me", human("me", "Mel", null)), Map.of());

        assertThat(screen.questionImageUrls()).containsExactly("https://cdn/1.webp", "https://cdn/3.webp");
    }

    private static DuelPlayer human(String playerId, String pseudonym, @Nullable EquippedTitle title) {
        return new DuelPlayer(DuelPlayerCard.human(profile(playerId, pseudonym, false),
                duel(playerId, 1_000, 1_000, 0, 0, 0, 0)), title);
    }

    private static DuelScreen screenOf(Game game, Map<String, DuelPlayer> players, Map<String, TopicItem> titleTopics) {
        return DuelScreen.of(game, GameSeats.of(game, ME).orElseThrow(), TOPIC, players, titleTopics, Language.FR);
    }
}
