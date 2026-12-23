package com.joutio.bff.screen.challenges;

import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.bff.screen.shared.PlayerRooms;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeStatus;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.query.Challenge;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.model.TopicCategory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.card;
import static com.joutio.bff.screen.ScreenFixtures.challenge;
import static com.joutio.bff.screen.ScreenFixtures.page;
import static com.joutio.bff.screen.ScreenFixtures.profile;
import static com.joutio.bff.screen.ScreenFixtures.room;
import static org.assertj.core.api.Assertions.assertThat;

class ChallengesScreenTest {

    private final Challenge received = challenge("c1", "ada", "me", "t1", "g1", 10);
    private final Challenge receivedFromUnknown = challenge("c2", "ghost", "me", "t1", null, 5);
    private final Challenge sent = challenge("c3", "me", "bob", "t2", null, 1);
    private final Challenge acceptedByMe = challenge("c4", "ada", "me", "t1", null, 3).toBuilder()
            .status(ChallengeStatus.ROOM_OPENED)
            .roomId(new RoomIdentifier("room-c4"))
            .build();
    private final Challenge acceptedByBob = challenge("c5", "me", "bob", "t2", null, 2).toBuilder()
            .status(ChallengeStatus.ACCEPTED)
            .build();

    private final PlayerRooms rooms = PlayerRooms.of(ME, List.of(
            room("r1", RoomOrigin.CHALLENGE, RoomStatus.WAITING_PLAYERS, "t1", "ada", "me"),
            room("r2", RoomOrigin.SHARED, RoomStatus.WAITING_PLAYERS, "t2", "me"),
            room("r3", RoomOrigin.SHARED, RoomStatus.WAITING_PLAYERS, "t-draft", "me")));

    private final Map<String, PlayerCard> players = PlayerCard.byId(List.of(
            profile("ada", "Ada", false),
            profile("bob", "Bob", true)));
    private final Map<String, TopicItem> topics = TopicItem.byId(List.of(
            card("t1", TopicCategory.HISTORY, "Histoire", null),
            card("t2", TopicCategory.SCIENCE, "Science", null)), Language.FR);

    private final ChallengesScreen screen = ChallengesScreen.of(ME, page(7, List.of(received, receivedFromUnknown)),
            List.of(sent), List.of(acceptedByMe, acceptedByBob), rooms, players, topics);

    @Test
    void acceptedChallenges_followTheirRoomFromBothSides() {
        assertThat(screen.accepted()).containsExactly(
                new AcceptedChallengeItem("c4", players.get("ada"), topics.get("t1"), false, false,
                        ChallengeStatus.ROOM_OPENED, "room-c4"),
                new AcceptedChallengeItem("c5", players.get("bob"), topics.get("t2"), false, true,
                        ChallengeStatus.ACCEPTED, null));
    }

    @Test
    void each_line_shows_the_other_player_and_the_topic_and_only_a_sent_challenge_can_be_reminded() {
        ChallengeItem first = screen.received().content().getFirst();
        assertThat(first.opponent().pseudonym()).isEqualTo("Ada");
        assertThat(first.rematch()).isTrue();
        assertThat(first.remindableAt()).isNull();
        ChallengeItem mineSent = screen.sent().getFirst();
        assertThat(mineSent.opponent().premium()).isTrue();
        assertThat(mineSent.remindableAt()).isEqualTo(sent.remindableAt());
    }

    @Test
    void a_line_whose_player_or_topic_is_not_readable_yet_is_not_shown_and_the_received_count_is_matchmaking_s() {
        assertThat(screen.received().content()).extracting(ChallengeItem::challengeId).containsExactly("c1");
        assertThat(screen.sharedRooms()).extracting(RoomItem::roomId).containsExactly("r2");
        assertThat(screen.counts()).isEqualTo(new ChallengesScreen.Counts(7, 1, 2));
    }

    @Test
    void a_shared_room_nobody_joined_has_no_opponent() {
        assertThat(screen.sharedRooms().getFirst().opponent()).isNull();
        assertThat(screen.challengeRooms().getFirst().opponent().playerId()).isEqualTo("ada");
    }

    @Test
    void the_players_and_topics_to_read_are_gathered_once_from_challenges_and_rooms() {
        List<Challenge> challenges = List.of(received, sent);

        assertThat(ChallengesScreen.opponentIds(ME, challenges, rooms)).containsExactly("ada", "bob");
        assertThat(ChallengesScreen.topicIds(challenges, rooms)).containsExactly("t1", "t2", "t-draft");
    }
}
