package com.joutio.bff.catalog.infrastructure.in.declaration.room;

import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import com.joutio.bff.catalog.infrastructure.in.declaration.room.request.AcceptRoomInvitationRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.room.request.CancelRoomRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.room.request.DeclineRoomInvitationRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.room.request.RemindRoomRequest;
import com.joutio.bff.account.TestSessions;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomCancelReason;
import com.joutio.matchmaking.domain.query.MatchmakingQuery;
import com.joutio.matchmaking.domain.query.RoomQuery;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RoomCatalogTest {

    private static final RoomIdentifier ROOM = new RoomIdentifier("r1");

    private final RoomCatalog catalog = new RoomCatalog();

    @Test
    void a_room_and_a_ticket_are_open_to_any_player() {
        SubscribableQueryDeclaration<?> room = catalog.room();
        SubscribableQueryDeclaration<?> ticket = catalog.matchmaking();

        assertThat(room.query("r1")).isEqualTo(new RoomQuery.GetRoomQuery(ROOM));
        assertThat(room.canSubscribe(TestSessions.player("u2"), "r1")).isTrue();
        assertThat(ticket.query("m1")).isEqualTo(new MatchmakingQuery.GetMatchmakingQuery(new MatchmakingIdentifier("m1")));
        assertThat(ticket.canSubscribe(TestSessions.player("u2"), "m1")).isTrue();
    }

    @Test
    void commands_act_on_behalf_of_the_current_player() {
        RoomCommand.AcceptRoomInvitationCommand accept = (RoomCommand.AcceptRoomInvitationCommand) catalog
                .acceptRoomInvitation().command(TestSessions.player("u2"), new AcceptRoomInvitationRequest("r1")).toCompletableFuture().join();
        assertThat(accept.roomId()).isEqualTo(ROOM);
        assertThat(accept.playerId()).isEqualTo(new PlayerIdentifier("u2"));

        RoomCommand.DeclineRoomInvitationCommand decline = (RoomCommand.DeclineRoomInvitationCommand) catalog
                .declineRoomInvitation().command(TestSessions.player("u2"), new DeclineRoomInvitationRequest("r1")).toCompletableFuture().join();
        assertThat(decline.playerId()).isEqualTo(new PlayerIdentifier("u2"));

        RoomCommand.CancelRoomCommand cancel = (RoomCommand.CancelRoomCommand) catalog
                .cancelRoom().command(TestSessions.player("u1"), new CancelRoomRequest("r1")).toCompletableFuture().join();
        assertThat(cancel.playerId()).isEqualTo(new PlayerIdentifier("u1"));
        assertThat(cancel.reason()).isEqualTo(RoomCancelReason.PLAYER_CANCELLED);

        RoomCommand.RemindRoomCommand remind = (RoomCommand.RemindRoomCommand) catalog
                .remindRoom().command(TestSessions.player("u1"), new RemindRoomRequest("r1")).toCompletableFuture().join();
        assertThat(remind.roomId()).isEqualTo(ROOM);
    }
}
