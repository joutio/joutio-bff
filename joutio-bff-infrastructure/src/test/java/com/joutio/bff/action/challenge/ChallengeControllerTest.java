package com.joutio.bff.action.challenge;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.shared.infrastructure.in.api.TestSecurity;
import com.joutio.matchmaking.domain.command.ChallengeCommand;
import com.joutio.matchmaking.domain.command.ChallengeCommand.AcceptChallengeCommand;
import com.joutio.matchmaking.domain.command.ChallengeCommand.CancelChallengeCommand;
import com.joutio.matchmaking.domain.command.ChallengeCommand.DeclineChallengeCommand;
import com.joutio.matchmaking.domain.command.ChallengeCommand.IssueChallengeCommand;
import com.joutio.matchmaking.domain.command.ChallengeCommand.RemindChallengeCommand;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeCancelReason;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Les actions d'un défi : chacune part à matchmaking au nom du joueur connecté, avec sa seule intention. */
class ChallengeControllerTest {

    private static final ChallengeIdentifier CHALLENGE = new ChallengeIdentifier("c1");
    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("user-1");

    private final List<ChallengeCommand> sent = new ArrayList<>();
    private final CommandGateway commands = mock(CommandGateway.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        when(commands.send(any())).thenAnswer(invocation -> {
            sent.add(invocation.getArgument(0));
            return CompletableFuture.completedFuture(null);
        });
        mockMvc = MockMvcBuilders.standaloneSetup(new ChallengeController(commands))
                .setCustomArgumentResolvers(TestSessions.resolver())
                .build();
        TestSecurity.authenticate("user-1");
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void issuing_a_rematch_names_the_challenge_and_answers_201_with_its_id() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/challenges")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"topicId\":\"t1\",\"opponentId\":\"user-2\",\"gameId\":\"g1\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();

        IssueChallengeCommand issue = (IssueChallengeCommand) single();
        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.challengeId").value(issue.challengeId().value()));
        assertThat(issue).isEqualTo(new IssueChallengeCommand(issue.challengeId(), PLAYER,
                new PlayerIdentifier("user-2"), new TopicIdentifier("t1"), new GameIdentifier("g1")));
    }

    @Test
    void a_challenge_without_opponent_is_refused_before_matchmaking() throws Exception {
        mockMvc.perform(post("/api/challenges")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"topicId\":\"t1\"}"))
                .andExpect(status().isBadRequest());

        assertThat(sent).isEmpty();
    }

    @Test
    void accepting_declining_reminding_and_cancelling_answer_204() throws Exception {
        perform204(put("/api/challenges/c1/acceptance"));
        perform204(put("/api/challenges/c1/refusal"));
        perform204(post("/api/challenges/c1/reminders"));
        perform204(delete("/api/challenges/c1"));

        assertThat(sent).containsExactly(
                new AcceptChallengeCommand(CHALLENGE, PLAYER),
                new DeclineChallengeCommand(CHALLENGE, PLAYER),
                new RemindChallengeCommand(CHALLENGE, PLAYER),
                new CancelChallengeCommand(CHALLENGE, PLAYER, ChallengeCancelReason.PLAYER_CANCELLED));
    }

    private void perform204(MockHttpServletRequestBuilder request) throws Exception {
        MvcResult result = mockMvc.perform(request).andExpect(request().asyncStarted()).andReturn();
        mockMvc.perform(asyncDispatch(result)).andExpect(status().isNoContent());
    }

    private ChallengeCommand single() {
        assertThat(sent).hasSize(1);
        return sent.getFirst();
    }
}
