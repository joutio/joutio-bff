package com.joutio.bff.screen.shell;

import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.bff.screen.shared.PlayerRooms;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.game.domain.query.Game;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.query.Challenge;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.query.NotificationInbox;
import com.joutio.theme.domain.model.TopicCategory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.joutio.bff.screen.GameFixtures.game;
import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.card;
import static com.joutio.bff.screen.ScreenFixtures.challenge;
import static com.joutio.bff.screen.ScreenFixtures.profile;
import static com.joutio.bff.screen.ScreenFixtures.room;
import static org.assertj.core.api.Assertions.assertThat;

class ShellScreenTest {

    private final NotificationInbox inbox = new NotificationInbox(new PlayerIdentifier("me"), 3, 7);
    private final Challenge rematch = challenge("c1", "bob", "me", "t1", "g1", 5);
    private final PlayerRooms rooms = PlayerRooms.of(ME, List.of(
            room("r1", RoomOrigin.CHALLENGE, RoomStatus.WAITING_PLAYERS, "t1", "ada", "me"),
            room("r2", RoomOrigin.SHARED, RoomStatus.WAITING_PLAYERS, "t1", "me")));
    private final Map<String, TopicItem> topics =
            TopicItem.byId(List.of(card("t1", TopicCategory.HISTORY, "Histoire", null)), Language.FR);

    @Test
    void the_shell_offers_the_latest_received_rematch_with_its_author_and_topic() {
        ShellScreen shell = ShellScreen.of(ME, inbox, 2, rooms, rematch, List.of(),
                PlayerCard.byId(List.of(profile("bob", "Bob", true))), topics);

        assertThat(shell.unreadNotifications()).isEqualTo(3);
        assertThat(shell.incomingRematch()).isNotNull();
        assertThat(shell.incomingRematch().challengeId()).isEqualTo("c1");
        assertThat(shell.incomingRematch().challenger().premium()).isTrue();
        assertThat(shell.incomingRematch().topic().name()).isEqualTo("Histoire");
    }

    @Test
    void the_badge_counts_received_challenges_and_waiting_challenge_rooms_but_no_shared_room() {
        assertThat(ShellScreen.of(ME, inbox, 2, rooms, null, List.of(), Map.of(), Map.of()).challengesBadge()).isEqualTo(3);
    }

    @Test
    void without_the_author_profile_yet_no_rematch_is_offered() {
        assertThat(ShellScreen.of(ME, inbox, 1, rooms, rematch, List.of(), Map.of(), topics).incomingRematch()).isNull();
    }

    @Test
    void the_active_games_show_their_topic_and_human_opponent_and_a_training_has_none() {
        Game duel = game("g1", GameStatus.IN_PROGRESS, "ada", PlayerType.HUMAN, 0, 0, List.of());
        Game training = game("g2", GameStatus.IN_PROGRESS, "bot", PlayerType.BOT, 0, 0, List.of());
        Game unknownOpponent = game("g3", GameStatus.IN_PROGRESS, "zoe", PlayerType.HUMAN, 0, 0, List.of());
        List<Game> games = List.of(duel, training, unknownOpponent);

        ShellScreen shell = ShellScreen.of(ME, inbox, 0, rooms, null, games,
                PlayerCard.byId(List.of(profile("ada", "Ada", false))), topics);

        assertThat(ShellScreen.playerIds(ME, null, games)).containsExactly("ada", "zoe");
        assertThat(ShellScreen.topicIds(null, games)).containsExactly("t1");
        assertThat(shell.activeGames()).extracting(ShellScreen.ActiveGame::gameId).containsExactly("g1", "g2");
        assertThat(shell.activeGames().getFirst().opponent().pseudonym()).isEqualTo("Ada");
        assertThat(shell.activeGames().get(1).opponent()).isNull();
    }
}
