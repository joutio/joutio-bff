package com.joutio.bff.room.application.aggregate;

import com.joutio.bff.session.TestSessions;
import com.joutio.bff.room.application.service.TestRooms;
import com.joutio.bff.room.domain.command.CreateBotRoomCommand;
import com.joutio.bff.room.domain.command.CreateChallengeCommand;
import com.joutio.bff.room.domain.command.CreateSharedRoomCommand;
import com.joutio.bff.room.domain.command.EnterMatchmakingCommand;
import com.joutio.bff.room.domain.model.DuelLimits;
import com.joutio.bff.room.domain.model.DuelistSnapshot;
import com.joutio.bff.room.domain.model.GameSeat;
import com.joutio.bff.room.domain.model.OpenRoom;
import com.joutio.bff.room.domain.model.OpponentStatus;
import com.joutio.bff.room.domain.model.PlayableTopic;
import com.joutio.bff.room.domain.model.RematchSource;
import com.joutio.bff.room.domain.model.RoomRules;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.game.domain.exception.GameProblems;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.exception.TopicProblems;
import com.joutio.theme.domain.model.TopicStatus;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Règles de création des duels : adversaire actif, sujet jouable, aucun blocage, revanche valide, un seul défi en
 * attente par paire et par sujet (dans les deux sens), un salon partagé par sujet, quotas par type de salle créée et
 * selon le plan. Les salons bot ont leur propre quota et ne bloquent jamais un salon partagé (ni l'inverse).
 */
class DuelistAggregateTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    private static final String ME = "me";
    private static final String OTHER = "other";
    private static final String TOPIC = "topic-1";
    private static final DuelLimits LIMITS = new DuelLimits(5, 5, 20, 20, 5);

    @Nested
    class Challenge {

        @Test
        void a_challenge_invites_the_opponent() {
            RoomCommand.CreateRoomCommand command = duelist().challenge(
                    challenge(OTHER, null), active(), playable(), Optional.empty(), NOW);

            assertThat(command.origin()).isEqualTo(RoomOrigin.CHALLENGE);
            assertThat(command.initiatorId()).isEqualTo(player(ME));
            assertThat(command.inviteeId()).isEqualTo(player(OTHER));
            assertThat(command.sourceGameId()).isNull();
            assertThat(command.createdAt()).isEqualTo(NOW);
        }

        @Test
        void a_deleted_opponent_is_refused() {
            OpponentStatus deleted = new OpponentStatus(player(OTHER), AccountStatus.DELETED, null, true);

            assertThatThrownBy(() -> duelist().challenge(challenge(OTHER, null), deleted, playable(), Optional.empty(), NOW))
                    .is(problem(BffError.CHALLENGE_OPPONENT_DELETED));
        }

        @Test
        void a_suspended_opponent_is_refused() {
            OpponentStatus suspended = new OpponentStatus(
                    player(OTHER), AccountStatus.SUSPENDED, NOW.plusSeconds(3_600), true);

            assertThatThrownBy(() -> duelist().challenge(challenge(OTHER, null), suspended, playable(), Optional.empty(), NOW))
                    .is(problem(BffError.CHALLENGE_OPPONENT_SUSPENDED));
        }

        @Test
        void an_unreadable_account_does_not_block_but_a_missing_profile_does() {
            OpponentStatus unknown = new OpponentStatus(player(OTHER), null, null, true);
            OpponentStatus withoutProfile = new OpponentStatus(player(OTHER), null, null, false);

            assertThatCode(() -> duelist().challenge(challenge(OTHER, null), unknown, playable(), Optional.empty(), NOW))
                    .doesNotThrowAnyException();
            assertThatThrownBy(() -> duelist().challenge(challenge(OTHER, null), withoutProfile, playable(), Optional.empty(), NOW))
                    .is(problem(BffError.PLAYER_NOT_FOUND));
        }

        @Test
        void an_unpublished_topic_is_refused() {
            PlayableTopic draft = new PlayableTopic(topic(TOPIC), TopicStatus.DRAFT);

            assertThatThrownBy(() -> duelist().challenge(challenge(OTHER, null), active(), draft, Optional.empty(), NOW))
                    .isInstanceOf(TopicProblems.TopicUnavailableProblem.class);
        }

        @Test
        void a_blocked_opponent_is_refused() {
            DuelistAggregate duelist = DuelistAggregate.from(snapshot(false, LIMITS, List.of(), Set.of(player(OTHER))));

            assertThatThrownBy(() -> duelist.challenge(challenge(OTHER, null), active(), playable(), Optional.empty(), NOW))
                    .is(problem(BffError.PLAYER_UNAVAILABLE));
        }

        @Test
        void a_rematch_opens_a_rematch_room_with_its_source_game() {
            RematchSource source = source(seat(ME, false), seat(OTHER, false));

            RoomCommand.CreateRoomCommand command = duelist().challenge(
                    challenge(OTHER, "game-1"), active(), playable(), Optional.of(source), NOW);

            assertThat(command.origin()).isEqualTo(RoomOrigin.REMATCH);
            assertThat(command.sourceGameId()).isEqualTo(new GameIdentifier("game-1"));
        }

        @Test
        void a_rematch_of_an_unknown_game_is_not_found() {
            assertThatThrownBy(() -> duelist().challenge(challenge(OTHER, "game-1"), active(), playable(), Optional.empty(), NOW))
                    .isInstanceOf(GameProblems.GameNotFoundProblem.class);
        }

        @Test
        void a_rematch_is_refused_when_the_challenger_did_not_play() {
            RematchSource source = source(seat("someone-else", false), seat(OTHER, false));

            assertThatThrownBy(() -> duelist().challenge(challenge(OTHER, "game-1"), active(), playable(), Optional.of(source), NOW))
                    .is(problem(BffError.REMATCH_NOT_ALLOWED));
        }

        @Test
        void a_bot_duel_cannot_be_rematched() {
            RematchSource source = source(seat(ME, false), seat("bot-1", true));

            assertThatThrownBy(() -> duelist().challenge(challenge(OTHER, "game-1"), active(), playable(), Optional.of(source), NOW))
                    .is(problem(BffError.INVALID_REMATCH));
        }

        @Test
        void a_rematch_is_refused_against_another_opponent() {
            RematchSource source = source(seat(ME, false), seat(OTHER, false));

            assertThatThrownBy(() -> duelist().challenge(challenge("other-1", "game-1"), active(), playable(), Optional.of(source), NOW))
                    .is(problem(BffError.INVALID_REMATCH));
        }

        @Test
        void a_symmetric_duplicate_on_the_same_topic_is_refused() {
            DuelistAggregate duelist = withRooms(invitation("r1", OTHER, ME, TOPIC));

            assertThatThrownBy(() -> duelist.challenge(challenge(OTHER, null), active(), playable(), Optional.empty(), NOW))
                    .is(problem(BffError.CHALLENGE_ALREADY_PENDING));
        }

        @Test
        void the_same_opponent_can_be_challenged_on_another_topic() {
            DuelistAggregate duelist = withRooms(invitation("r1", ME, OTHER, "topic-2"));

            assertThatCode(() -> duelist.challenge(challenge(OTHER, null), active(), playable(), Optional.empty(), NOW))
                    .doesNotThrowAnyException();
        }

        @Test
        void a_new_challenge_is_allowed_once_the_last_one_was_accepted() {
            DuelistAggregate duelist = withRooms(room("r1", ME, OTHER, TOPIC, RoomOrigin.CHALLENGE, RoomStatus.WAITING_PLAYERS));

            assertThatCode(() -> duelist.challenge(challenge(OTHER, null), active(), playable(), Optional.empty(), NOW))
                    .doesNotThrowAnyException();
        }

        @Test
        void only_sent_invitations_consume_the_quota() {
            DuelLimits oneChallenge = new DuelLimits(1, 5, 20, 20, 5);
            DuelistAggregate full = DuelistAggregate.from(snapshot(false, oneChallenge, List.of(
                    invitation("r1", ME, "a", "topic-2"),
                    invitation("r2", "b", ME, "topic-3")), Set.of()));
            DuelistAggregate received = DuelistAggregate.from(snapshot(false, oneChallenge, List.of(
                    invitation("r2", "b", ME, "topic-3")), Set.of()));

            assertThatThrownBy(() -> full.challenge(challenge(OTHER, null), active(), playable(), Optional.empty(), NOW))
                    .is(problem(BffError.CHALLENGE_QUOTA_EXCEEDED));
            assertThatCode(() -> received.challenge(challenge(OTHER, null), active(), playable(), Optional.empty(), NOW))
                    .doesNotThrowAnyException();
        }

        @Test
        void premium_raises_the_quota() {
            DuelLimits limits = new DuelLimits(1, 1, 2, 2, 5);
            List<OpenRoom> rooms = List.of(invitation("r1", ME, "a", "topic-2"));
            DuelistAggregate free = DuelistAggregate.from(snapshot(false, limits, rooms, Set.of()));
            DuelistAggregate premium = DuelistAggregate.from(snapshot(true, limits, rooms, Set.of()));

            assertThatThrownBy(() -> free.challenge(challenge(OTHER, null), active(), playable(), Optional.empty(), NOW))
                    .is(problem(BffError.CHALLENGE_QUOTA_EXCEEDED));
            assertThatCode(() -> premium.challenge(challenge(OTHER, null), active(), playable(), Optional.empty(), NOW))
                    .doesNotThrowAnyException();
        }

        @Test
        void zero_means_unlimited() {
            DuelLimits unlimited = new DuelLimits(0, 0, 0, 0, 0);
            DuelistAggregate duelist = DuelistAggregate.from(snapshot(false, unlimited, List.of(
                    invitation("r1", ME, "a", "topic-2")), Set.of()));

            assertThatCode(() -> duelist.challenge(challenge(OTHER, null), active(), playable(), Optional.empty(), NOW))
                    .doesNotThrowAnyException();
            assertThat(unlimited.maxBotRooms()).isEqualTo(Integer.MAX_VALUE);
        }
    }

    @Nested
    class SharedRoom {

        @Test
        void a_second_shared_room_on_the_same_topic_is_refused() {
            DuelistAggregate duelist = withRooms(shared("r1", ME, TOPIC));

            assertThatThrownBy(() -> duelist.openSharedRoom(sharedRoom(), playable(), NOW))
                    .is(problem(BffError.ROOM_ALREADY_OPEN_ON_TOPIC));
        }

        @Test
        void rooms_of_other_origins_are_ignored() {
            DuelistAggregate duelist = DuelistAggregate.from(snapshot(false, new DuelLimits(5, 1, 20, 20, 5), List.of(
                    room("r1", ME, OTHER, TOPIC, RoomOrigin.CHALLENGE, RoomStatus.WAITING_PLAYERS),
                    room("r2", ME, OTHER, TOPIC, RoomOrigin.MATCHMAKING, RoomStatus.WAITING_PLAYERS),
                    bot("r3", ME, TOPIC)), Set.of()));

            RoomCommand.CreateRoomCommand command = duelist.openSharedRoom(sharedRoom(), playable(), NOW);

            assertThat(command.origin()).isEqualTo(RoomOrigin.SHARED);
            assertThat(command.inviteeId()).isNull();
        }

        @Test
        void a_shared_room_of_another_player_is_ignored() {
            DuelistAggregate duelist = withRooms(shared("r1", OTHER, TOPIC));

            assertThatCode(() -> duelist.openSharedRoom(sharedRoom(), playable(), NOW)).doesNotThrowAnyException();
        }

        @Test
        void the_shared_rooms_quota_applies() {
            DuelistAggregate duelist = DuelistAggregate.from(snapshot(false, new DuelLimits(5, 1, 20, 20, 5), List.of(
                    shared("r1", ME, "topic-2")), Set.of()));

            assertThatThrownBy(() -> duelist.openSharedRoom(sharedRoom(), playable(), NOW))
                    .is(problem(BffError.ROOM_QUOTA_EXCEEDED));
        }
    }

    @Nested
    class BotRoom {

        @Test
        void a_bot_room_is_allowed_while_a_shared_room_is_open_on_the_same_topic() {
            DuelistAggregate duelist = withRooms(shared("r1", ME, TOPIC));

            RoomCommand.CreateRoomCommand command = duelist.openBotRoom(botRoom(), playable(), NOW);

            assertThat(command.origin()).isEqualTo(RoomOrigin.BOT);
            assertThat(command.inviteeId()).isEqualTo(player(JoutioConstants.SYSTEM_USER_ID));
            assertThat(command.botDifficulty()).isEqualTo(BotDifficulty.HARD);
        }

        @Test
        void bot_rooms_have_their_own_quota() {
            DuelistAggregate duelist = DuelistAggregate.from(snapshot(false, new DuelLimits(5, 5, 20, 20, 1), List.of(
                    bot("r1", ME, TOPIC)), Set.of()));

            assertThatThrownBy(() -> duelist.openBotRoom(botRoom(), playable(), NOW))
                    .is(problem(BffError.ROOM_QUOTA_EXCEEDED));
        }

        @Test
        void an_unpublished_topic_is_refused() {
            PlayableTopic unknown = new PlayableTopic(topic(TOPIC), null);

            assertThatThrownBy(() -> duelist().openBotRoom(botRoom(), unknown, NOW))
                    .isInstanceOf(TopicProblems.TopicUnavailableProblem.class);
        }
    }

    @Nested
    class Matchmaking {

        @Test
        void the_ticket_carries_the_rating_language_coverage_and_blocked_players() {
            DuelistSnapshot snapshot = new DuelistSnapshot(
                    player(ME), false, LIMITS, List.of(), Set.of(player(OTHER)), new Rating(842), Language.EN);

            MatchmakingCommand.StartMatchmakingCommand command = DuelistAggregate.from(snapshot)
                    .enterMatchmaking(matchmaking(), playable(), TopicLanguageCoverage.empty(), NOW);

            assertThat(command.playerId()).isEqualTo(player(ME));
            assertThat(command.rating()).isEqualTo(new Rating(842));
            assertThat(command.languages()).containsExactly(Language.EN);
            assertThat(command.topicCoverage()).isEqualTo(TopicLanguageCoverage.empty());
            assertThat(command.excludedPlayers().contains(player(OTHER))).isTrue();
        }

        @Test
        void a_player_without_progression_gets_the_default_rating() {
            MatchmakingCommand.StartMatchmakingCommand command = duelist()
                    .enterMatchmaking(matchmaking(), playable(), TopicLanguageCoverage.empty(), NOW);

            assertThat(command.rating()).isEqualTo(RoomRules.DEFAULT_RATING);
        }

        @Test
        void an_unpublished_topic_is_refused() {
            PlayableTopic draft = new PlayableTopic(topic(TOPIC), TopicStatus.DRAFT);

            assertThatThrownBy(() -> duelist().enterMatchmaking(matchmaking(), draft, TopicLanguageCoverage.empty(), NOW))
                    .isInstanceOf(TopicProblems.TopicUnavailableProblem.class);
        }
    }

    @Test
    void the_snapshot_is_the_state_it_was_restored_from() {
        DuelistSnapshot snapshot = snapshot(true, LIMITS, List.of(shared("r1", ME, TOPIC)), Set.of(player(OTHER)));

        DuelistAggregate duelist = DuelistAggregate.from(snapshot);

        assertThat(duelist.snapshot()).isEqualTo(snapshot);
        assertThat(duelist.getId()).isEqualTo(player(ME));
    }

    private static DuelistAggregate duelist() {
        return withRooms();
    }

    private static DuelistAggregate withRooms(OpenRoom... rooms) {
        return DuelistAggregate.from(snapshot(false, LIMITS, List.of(rooms), Set.of()));
    }

    private static DuelistSnapshot snapshot(boolean premium,
                                            DuelLimits limits,
                                            List<OpenRoom> rooms,
                                            Set<PlayerIdentifier> blocked) {
        return new DuelistSnapshot(player(ME), premium, limits, rooms, blocked, null, Language.FR);
    }

    private static CreateChallengeCommand challenge(String opponent, @Nullable String gameId) {
        GameIdentifier sourceGameId = null;
        if (gameId != null) {
            sourceGameId = new GameIdentifier(gameId);
        }
        return new CreateChallengeCommand(TestSessions.player(ME), player(opponent), topic(TOPIC), sourceGameId);
    }

    private static CreateSharedRoomCommand sharedRoom() {
        return new CreateSharedRoomCommand(TestSessions.player(ME), topic(TOPIC));
    }

    private static CreateBotRoomCommand botRoom() {
        return new CreateBotRoomCommand(TestSessions.player(ME), topic(TOPIC), BotDifficulty.HARD);
    }

    private static EnterMatchmakingCommand matchmaking() {
        return new EnterMatchmakingCommand(TestSessions.player(ME), topic(TOPIC));
    }

    private static OpponentStatus active() {
        return new OpponentStatus(player(OTHER), AccountStatus.ACTIVE, null, true);
    }

    private static PlayableTopic playable() {
        return new PlayableTopic(topic(TOPIC), TopicStatus.PUBLISHED);
    }

    private static RematchSource source(GameSeat... seats) {
        return new RematchSource(new GameIdentifier("game-1"), List.of(seats));
    }

    private static GameSeat seat(String playerId, boolean bot) {
        return new GameSeat(player(playerId), bot);
    }

    private static OpenRoom invitation(String id, String initiator, String opponent, String topic) {
        return room(id, initiator, opponent, topic, RoomOrigin.CHALLENGE, RoomStatus.INVITED);
    }

    private static OpenRoom shared(String id, String initiator, String topic) {
        return room(id, initiator, null, topic, RoomOrigin.SHARED, RoomStatus.WAITING_PLAYERS);
    }

    private static OpenRoom bot(String id, String initiator, String topic) {
        return room(id, initiator, JoutioConstants.SYSTEM_USER_ID, topic, RoomOrigin.BOT, RoomStatus.WAITING_PLAYERS);
    }

    private static OpenRoom room(String id,
                                 String initiator,
                                 @Nullable String invitee,
                                 String topic,
                                 RoomOrigin origin,
                                 RoomStatus status) {
        return OpenRoom.of(TestRooms.room(id, initiator, invitee, topic, origin, status));
    }

    private static PlayerIdentifier player(String id) {
        return new PlayerIdentifier(id);
    }

    private static TopicIdentifier topic(String id) {
        return new TopicIdentifier(id);
    }
}
