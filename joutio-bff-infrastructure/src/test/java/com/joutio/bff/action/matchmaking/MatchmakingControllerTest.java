package com.joutio.bff.action.matchmaking;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.shared.infrastructure.in.api.TestSecurity;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.command.MatchmakingCommand.CancelMatchmakingCommand;
import com.joutio.matchmaking.domain.command.MatchmakingCommand.StartMatchmakingCommand;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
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

/** La recherche d'adversaire : lancée, elle désigne son écran ; l'annuler répond {@code 204}. */
class MatchmakingControllerTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("user-1");

    private final List<MatchmakingCommand> sent = new ArrayList<>();
    private final CommandGateway commands = mock(CommandGateway.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        when(commands.send(any())).thenAnswer(invocation -> {
            sent.add(invocation.getArgument(0));
            return CompletableFuture.completedFuture(null);
        });
        mockMvc = MockMvcBuilders.standaloneSetup(new MatchmakingController(commands))
                .setCustomArgumentResolvers(TestSessions.resolver())
                .build();
        TestSecurity.authenticate("user-1");
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void a_search_starts_and_answers_201_with_its_screen() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/matchmakings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"topicId\":\"t1\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();

        assertThat(sent).hasSize(1);
        StartMatchmakingCommand start = (StartMatchmakingCommand) sent.getFirst();
        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location",
                        "/api/screens/matchmakings/" + start.matchmakingId().value()))
                .andExpect(jsonPath("$.matchmakingId").value(start.matchmakingId().value()));
        assertThat(start.playerId()).isEqualTo(PLAYER);
        assertThat(start.topicId()).isEqualTo(new TopicIdentifier("t1"));
    }

    @Test
    void cancelling_answers_204() throws Exception {
        MvcResult result = mockMvc.perform(delete("/api/matchmakings/k1"))
                .andExpect(request().asyncStarted())
                .andReturn();
        mockMvc.perform(asyncDispatch(result)).andExpect(status().isNoContent());

        assertThat(sent).containsExactly(new CancelMatchmakingCommand(new MatchmakingIdentifier("k1"), PLAYER,
                MatchmakingCancelReason.PLAYER_CANCELLED));
    }
}
