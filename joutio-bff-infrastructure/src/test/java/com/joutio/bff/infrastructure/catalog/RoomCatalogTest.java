package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.command.Caller;

import com.joutio.bff.application.query.Query;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.model.RoomCancelReason;
import com.joutio.matchmaking.domain.query.RoomQuery;
import com.joutio.bff.infrastructure.catalog.RoomCatalog.RoomCommandRequest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RoomCatalogTest {

    private final RoomCatalog catalog = new RoomCatalog();

    @Test
    void a_room_is_open_to_any_player_and_the_list_to_its_player_only() {
        Query<?, ?> room = catalog.room();
        Query<?, ?> list = catalog.roomsByPlayer();

        assertThat(room.query("r1")).isEqualTo(new RoomQuery.GetRoomQuery("r1"));
        assertThat(room.canSubscribe("u2", "r1")).isTrue();
        assertThat(list.query("u1")).isEqualTo(new RoomQuery.GetRoomsByPlayerQuery("u1"));
        assertThat(list.canSubscribe("u1", "u1")).isTrue();
        assertThat(list.canSubscribe("u2", "u1")).isFalse();
    }

    @Test
    void commands_act_on_behalf_of_the_current_player() {
        RoomCommandRequest body = new RoomCommandRequest("r1");

        assertThat(catalog.acceptRoomInvitation().command(Caller.player("u2"), body).toCompletableFuture().join())
                .isEqualTo(new RoomCommand.AcceptRoomInvitationCommand("r1", "u2"));
        assertThat(catalog.declineRoomInvitation().command(Caller.player("u2"), body).toCompletableFuture().join())
                .isEqualTo(new RoomCommand.DeclineRoomInvitationCommand("r1", "u2"));
        assertThat(catalog.cancelRoom().command(Caller.player("u1"), body).toCompletableFuture().join())
                .isEqualTo(new RoomCommand.CancelRoomCommand("r1", "u1", RoomCancelReason.PLAYER_CANCELLED));
        assertThat(catalog.remindRoom().command(Caller.player("u1"), body).toCompletableFuture().join())
                .isEqualTo(new RoomCommand.RemindRoomCommand("r1", "u1"));
    }
}
