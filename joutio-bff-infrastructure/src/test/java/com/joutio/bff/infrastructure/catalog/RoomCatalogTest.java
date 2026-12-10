package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.command.Caller;
import com.joutio.bff.application.query.Query;
import com.joutio.bff.infrastructure.catalog.RoomCatalog.RoomCommandRequest;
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
        Query<?, ?> room = catalog.room();
        Query<?, ?> ticket = catalog.matchmaking();

        assertThat(room.query("r1")).isEqualTo(new RoomQuery.GetRoomQuery(ROOM));
        assertThat(room.canSubscribe("u2", "r1")).isTrue();
        assertThat(ticket.query("m1")).isEqualTo(new MatchmakingQuery.GetMatchmakingQuery(new MatchmakingIdentifier("m1")));
        assertThat(ticket.canSubscribe("u2", "m1")).isTrue();
    }

    @Test
    void commands_act_on_behalf_of_the_current_player() {
        RoomCommandRequest body = new RoomCommandRequest("r1");

        RoomCommand.AcceptRoomInvitationCommand accept = (RoomCommand.AcceptRoomInvitationCommand) catalog
                .acceptRoomInvitation().command(Caller.player("u2"), body).toCompletableFuture().join();
        assertThat(accept.roomId()).isEqualTo(ROOM);
        assertThat(accept.playerId()).isEqualTo(new PlayerIdentifier("u2"));

        RoomCommand.DeclineRoomInvitationCommand decline = (RoomCommand.DeclineRoomInvitationCommand) catalog
                .declineRoomInvitation().command(Caller.player("u2"), body).toCompletableFuture().join();
        assertThat(decline.playerId()).isEqualTo(new PlayerIdentifier("u2"));

        RoomCommand.CancelRoomCommand cancel = (RoomCommand.CancelRoomCommand) catalog
                .cancelRoom().command(Caller.player("u1"), body).toCompletableFuture().join();
        assertThat(cancel.playerId()).isEqualTo(new PlayerIdentifier("u1"));
        assertThat(cancel.reason()).isEqualTo(RoomCancelReason.PLAYER_CANCELLED);

        RoomCommand.RemindRoomCommand remind = (RoomCommand.RemindRoomCommand) catalog
                .remindRoom().command(Caller.player("u1"), body).toCompletableFuture().join();
        assertThat(remind.roomId()).isEqualTo(ROOM);
    }
}
