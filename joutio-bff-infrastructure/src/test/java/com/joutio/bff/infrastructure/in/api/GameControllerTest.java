package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.GameService;
import com.joutio.bff.infrastructure.in.api.problem.BffProblemExceptionHandler;
import com.joutio.game.domain.exception.GameExceptions;
import com.joutio.game.domain.model.GameResultResponse;
import com.joutio.game.domain.model.GameStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GameControllerTest {

    private static final String USER_ID = "user-1";

    private final GameService gameService = mock(GameService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new GameController(gameService))
                .setControllerAdvice(new BffProblemExceptionHandler())
                .build();
        TestSecurity.authenticate(USER_ID);
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void active_games_are_no_longer_a_rest_read() throws Exception {
        mockMvc.perform(get("/api/games").param("active", "true"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void result_relays_the_game_result_of_the_reader() throws Exception {
        GameResultResponse response = new GameResultResponse("game-1", "topic-1", USER_ID, "opponent-1",
                GameStatus.FINISHED, 120, 90, USER_ID, false, null, 100, 20, 6, 3, 7, 7, 800, 900, List.of());
        when(gameService.result("game-1", USER_ID)).thenReturn(CompletableFuture.completedFuture(response));

        MvcResult mvcResult = mockMvc.perform(get("/api/games/game-1/result"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(mvcResult))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myScore").value(120))
                .andExpect(jsonPath("$.opponentId").value("opponent-1"))
                .andExpect(jsonPath("$.topicId").value("topic-1"))
                .andExpect(jsonPath("$.rating").value(800));
        verify(gameService).result("game-1", USER_ID);
    }

    @Test
    void result_returns_forbidden_for_a_non_participant() throws Exception {
        when(gameService.result("game-1", USER_ID))
                .thenReturn(CompletableFuture.failedFuture(
                        new GameExceptions.GameAccessDeniedProblem("game-1", USER_ID)));

        MvcResult mvcResult = mockMvc.perform(get("/api/games/game-1/result"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(mvcResult))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("urn:joutio:game:accessDenied"));
    }

    @Test
    void events_are_scoped_to_the_current_user() throws Exception {
        when(gameService.events("game-1", USER_ID))
                .thenReturn(CompletableFuture.completedFuture(List.of()));

        MvcResult mvcResult = mockMvc.perform(get("/api/games/game-1/events"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(mvcResult))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
        verify(gameService).events("game-1", USER_ID);
    }
}
