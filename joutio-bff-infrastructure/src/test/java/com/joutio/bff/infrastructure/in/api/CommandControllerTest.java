package com.joutio.bff.infrastructure.in.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.joutio.bff.application.command.Caller;
import com.joutio.bff.application.command.CommandResult;
import com.joutio.bff.application.command.Commands;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CommandControllerTest {

    private final Commands commands = mock(Commands.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new CommandController(commands)).build();
        TestSecurity.authenticate("user-1");
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void sends_the_body_for_the_current_player() throws Exception {
        when(commands.send(eq("join-room"), eq(Caller.player("user-1")), argThat((JsonNode body) ->
                body != null && body.path("roomId").asText().equals("r1"))))
                .thenReturn(CompletableFuture.completedFuture(new CommandResult(null, 4L)));

        MvcResult result = mockMvc.perform(post("/api/commands/join-room")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":\"r1\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(4));
    }

    @Test
    void sends_a_command_without_body() throws Exception {
        when(commands.send(eq("reset-score"), eq(Caller.player("user-1")), isNull()))
                .thenReturn(CompletableFuture.completedFuture(new CommandResult(null, null)));

        MvcResult result = mockMvc.perform(post("/api/commands/reset-score"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result)).andExpect(status().isOk());
    }
}
