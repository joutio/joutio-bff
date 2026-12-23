package com.joutio.bff.action.game;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.shared.infrastructure.in.api.TestSecurity;
import com.joutio.game.domain.command.GameCommand;
import com.joutio.game.domain.command.GameCommand.AnswerQuestionCommand;
import com.joutio.game.domain.command.GameCommand.ForfeitGameCommand;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.identifier.PlayerIdentifier;
import com.joutio.game.domain.identifier.RoundIdentifier;
import com.joutio.game.domain.model.Choice;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Les actions d'une partie : la réponse nomme sa manche dans le chemin, l'abandon est un état. */
class GameControllerTest {

    private static final GameIdentifier GAME = new GameIdentifier("g1");
    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("user-1");

    private final List<GameCommand> sent = new ArrayList<>();
    private final CommandGateway commands = mock(CommandGateway.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        when(commands.send(any())).thenAnswer(invocation -> {
            sent.add(invocation.getArgument(0));
            return CompletableFuture.completedFuture(null);
        });
        mockMvc = MockMvcBuilders.standaloneSetup(new GameController(commands))
                .setCustomArgumentResolvers(TestSessions.resolver())
                .build();
        TestSecurity.authenticate("user-1");
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void an_answer_names_its_round_and_carries_the_client_time() throws Exception {
        perform204(put("/api/games/g1/rounds/7/answer")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"choice\":\"C\",\"clientElapsedMs\":2400}"));

        assertThat(sent).containsExactly(
                new AnswerQuestionCommand(GAME, PLAYER, RoundIdentifier.ROUND_7, Choice.C, 2400L));
    }

    @Test
    void an_answer_without_a_choice_is_refused_before_game() throws Exception {
        mockMvc.perform(put("/api/games/g1/rounds/1/answer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        assertThat(sent).isEmpty();
    }

    @Test
    void forfeiting_answers_204() throws Exception {
        perform204(put("/api/games/g1/forfeit"));

        assertThat(sent).containsExactly(new ForfeitGameCommand(GAME, PLAYER));
    }

    private void perform204(MockHttpServletRequestBuilder builder) throws Exception {
        MvcResult result = mockMvc.perform(builder).andExpect(request().asyncStarted()).andReturn();
        mockMvc.perform(asyncDispatch(result)).andExpect(status().isNoContent());
    }
}
