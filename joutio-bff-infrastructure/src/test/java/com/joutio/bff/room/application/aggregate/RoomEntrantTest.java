package com.joutio.bff.room.application.aggregate;

import com.joutio.bff.room.domain.command.EnterRoomCommand;
import com.joutio.bff.room.domain.model.EnteredRoom;
import com.joutio.bff.room.domain.model.PlayableTopic;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.exception.RoomProblems;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.PlayerName;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.TopicXp;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.exception.TopicProblems;
import com.joutio.theme.domain.model.TopicStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Entrée dans une salle : salle connue, sujet jouable sauf partie lancée, aucun blocage avec qui a partagé le salon,
 * profil du joueur ; la commande porte son instantané et l'instant de l'entrée.
 */
class RoomEntrantTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    private static final PlayerIdentifier ME = new PlayerIdentifier("me");
    private static final PlayerIdentifier HOST = new PlayerIdentifier("host");
    private static final RoomIdentifier ROOM = new RoomIdentifier("room-1");
    private static final PlayableTopic PUBLISHED = new PlayableTopic(new TopicIdentifier("topic-1"), TopicStatus.PUBLISHED);
    private static final PlayableTopic DRAFT = new PlayableTopic(new TopicIdentifier("topic-1"), TopicStatus.DRAFT);
    private static final PlayerSnapshot SNAPSHOT =
            new PlayerSnapshot(new PlayerName("Alice"), Language.FR, new TopicXp(0), null);
    private static final EnterRoomCommand ENTER = new EnterRoomCommand(ROOM, ME, NOW);

    @Test
    void the_player_enters_with_their_snapshot_at_the_instant_of_the_entry() {
        RoomCommand.EnterRoomCommand command = entrant(shared(PUBLISHED, false), Set.of()).handle(ENTER);

        assertThat(command.roomId()).isEqualTo(ROOM);
        assertThat(command.playerId()).isEqualTo(ME);
        assertThat(command.player()).isEqualTo(SNAPSHOT);
        assertThat(command.enteredAt()).isEqualTo(NOW);
    }

    @Test
    void an_unknown_room_is_not_found() {
        RoomEntrant entrant = RoomEntrant.restore(ME, Optional.empty(), Set.of(), Optional.empty());

        assertThatThrownBy(() -> entrant.handle(ENTER)).isInstanceOf(RoomProblems.RoomNotFoundProblem.class);
    }

    @Test
    void a_room_of_an_unpublished_topic_is_refused_until_its_game_started() {
        assertThatThrownBy(() -> entrant(shared(DRAFT, false), Set.of()).handle(ENTER))
                .isInstanceOf(TopicProblems.TopicUnavailableProblem.class);
        assertThatCode(() -> entrant(shared(DRAFT, true), Set.of()).handle(ENTER)).doesNotThrowAnyException();
    }

    @Test
    void a_room_shared_by_a_blocked_player_is_refused() {
        assertThatThrownBy(() -> entrant(shared(PUBLISHED, false), Set.of(HOST)).handle(ENTER))
                .is(problem(BffError.PLAYER_UNAVAILABLE));
    }

    @Test
    void the_block_only_guards_the_rooms_shared_by_someone_else() {
        EnteredRoom challenge = new EnteredRoom(ROOM, PUBLISHED, RoomOrigin.CHALLENGE, HOST, false);
        EnteredRoom mine = new EnteredRoom(ROOM, PUBLISHED, RoomOrigin.SHARED, ME, false);

        assertThatCode(() -> entrant(challenge, Set.of(HOST)).handle(ENTER)).doesNotThrowAnyException();
        assertThatCode(() -> entrant(mine, Set.of(HOST)).handle(ENTER)).doesNotThrowAnyException();
    }

    @Test
    void a_player_without_a_profile_is_not_found() {
        RoomEntrant entrant = RoomEntrant.restore(ME, Optional.of(shared(PUBLISHED, false)), Set.of(), Optional.empty());

        assertThatThrownBy(() -> entrant.handle(ENTER)).is(problem(BffError.PLAYER_NOT_FOUND));
    }

    private static EnteredRoom shared(PlayableTopic topic, boolean gameStarted) {
        return new EnteredRoom(ROOM, topic, RoomOrigin.SHARED, HOST, gameStarted);
    }

    private static RoomEntrant entrant(EnteredRoom room, Set<PlayerIdentifier> blockRelations) {
        return RoomEntrant.restore(ME, Optional.of(room), blockRelations, Optional.of(SNAPSHOT));
    }
}
