package com.joutio.bff.action.room;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.shared.infrastructure.in.api.TestSecurity;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.command.RoomCommand.CancelRoomCommand;
import com.joutio.matchmaking.domain.command.RoomCommand.CreateBotRoomCommand;
import com.joutio.matchmaking.domain.command.RoomCommand.CreateSharedRoomCommand;
import com.joutio.matchmaking.domain.command.RoomCommand.RemindRoomCommand;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import com.joutio.matchmaking.domain.model.RoomCancelReason;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Les actions d'un salon : la variante se lit dans le corps, l'écran du salon est désigné par {@code Location}. */
class RoomControllerTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("user-1");
    private static final RoomIdentifier ROOM = new RoomIdentifier("r1");

    private final List<RoomCommand> sent = new ArrayList<>();
    private final CommandGateway commands = mock(CommandGateway.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        when(commands.send(any())).thenAnswer(invocation -> {
            sent.add(invocation.getArgument(0));
            return CompletableFuture.completedFuture(null);
        });
        mockMvc = MockMvcBuilders.standaloneSetup(new RoomController(commands))
                .setCustomArgumentResolvers(TestSessions.resolver())
                .build();
        TestSecurity.authenticate("user-1");
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void a_shared_room_is_created_and_answers_201_with_its_screen() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"topicId\":\"t1\",\"type\":\"SHARED\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();

        CreateSharedRoomCommand create = (CreateSharedRoomCommand) single();
        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/screens/rooms/" + create.roomId().value()))
                .andExpect(jsonPath("$.roomId").value(create.roomId().value()));
        assertThat(create.topicId()).isEqualTo(new TopicIdentifier("t1"));
        assertThat(create.initiatorId()).isEqualTo(PLAYER);
    }

    @Test
    void a_training_carries_its_bot_level() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"topicId\":\"t1\",\"type\":\"BOT\",\"difficulty\":\"HARD\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();
        mockMvc.perform(asyncDispatch(result)).andExpect(status().isCreated());

        CreateBotRoomCommand create = (CreateBotRoomCommand) single();
        assertThat(create.botDifficulty()).isEqualTo(BotDifficulty.HARD);
    }

    @Test
    void a_bot_level_on_a_shared_room_is_refused_before_matchmaking() throws Exception {
        mockMvc.perform(post("/api/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"topicId\":\"t1\",\"type\":\"SHARED\",\"difficulty\":\"HARD\"}"))
                .andExpect(status().isBadRequest());

        assertThat(sent).isEmpty();
    }

    @Test
    void cancelling_and_reminding_answer_204() throws Exception {
        perform204(delete("/api/rooms/r1"));
        perform204(post("/api/rooms/r1/reminders"));

        assertThat(sent).containsExactly(
                new CancelRoomCommand(ROOM, PLAYER, RoomCancelReason.PLAYER_CANCELLED),
                new RemindRoomCommand(ROOM, PLAYER));
    }

    private void perform204(MockHttpServletRequestBuilder builder) throws Exception {
        MvcResult result = mockMvc.perform(builder).andExpect(request().asyncStarted()).andReturn();
        mockMvc.perform(asyncDispatch(result)).andExpect(status().isNoContent());
    }

    private RoomCommand single() {
        assertThat(sent).hasSize(1);
        return sent.getFirst();
    }
}
