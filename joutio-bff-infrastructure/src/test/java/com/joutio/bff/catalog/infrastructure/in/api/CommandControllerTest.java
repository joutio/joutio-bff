package com.joutio.bff.catalog.infrastructure.in.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.application.port.in.SendCommandUseCase;
import com.joutio.bff.catalog.domain.query.CommandResult;
import com.joutio.bff.session.TestSessions;
import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.bff.shared.infrastructure.in.api.TestSecurity;
import jakarta.validation.Validation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CommandControllerTest {

    record JoinRequest(String roomId) {
    }

    record JoinRoomCommand(String roomId, String userId) {
    }

    record ResetScoreCommand(String userId) {
    }

    private static final SessionPlayer PLAYER = TestSessions.player("user-1");

    private final SendCommandUseCase commands = mock(SendCommandUseCase.class);
    private final CommandBodyReader bodies = new CommandBodyReader(new ObjectMapper(),
            Validation.buildDefaultValidatorFactory().getValidator());
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new CommandController(commands, bodies))
                .setCustomArgumentResolvers(TestSessions.resolver()).build();
        TestSecurity.authenticate("user-1");
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void sends_the_body_read_for_the_current_player() throws Exception {
        CommandDeclaration<JoinRequest> join =
                CommandDeclaration.of("join-room", JoinRequest.class, (session, body) -> new JoinRoomCommand(body.roomId(), session.userId().value()));
        doReturn(join).when(commands).command("join-room", PLAYER);
        when(commands.send(join, PLAYER, new JoinRequest("r1")))
                .thenReturn(CompletableFuture.completedFuture(new CommandResult("r1")));

        MvcResult result = mockMvc.perform(post("/api/commands/join-room")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":\"r1\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("r1"));
    }

    @Test
    void sends_a_command_without_body() throws Exception {
        CommandDeclaration<Void> reset = CommandDeclaration.of("reset-score", session -> new ResetScoreCommand(session.userId().value()));
        doReturn(reset).when(commands).command("reset-score", PLAYER);
        when(commands.send(org.mockito.ArgumentMatchers.eq(reset), org.mockito.ArgumentMatchers.eq(PLAYER), isNull()))
                .thenReturn(CompletableFuture.completedFuture(new CommandResult(null)));

        MvcResult result = mockMvc.perform(post("/api/commands/reset-score"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result)).andExpect(status().isOk());
    }
}
