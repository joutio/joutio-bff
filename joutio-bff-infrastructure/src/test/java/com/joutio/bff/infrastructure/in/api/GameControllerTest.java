package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.GameService;
import com.joutio.bff.infrastructure.in.api.problem.BffProblemExceptionHandler;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.identifier.TopicIdentifier;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.game.domain.query.Game;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
                .setMessageConverters(TestJson.converter())
                .setControllerAdvice(new BffProblemExceptionHandler())
                .build();
        TestSecurity.authenticate(USER_ID);
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void activeGamesAreThoseOfTheConnectedPlayer() throws Exception {
        when(gameService.activeGames(USER_ID)).thenReturn(CompletableFuture.completedFuture(
                List.of(new Game(
                        new GameIdentifier("game-1"),
                        3,
                        new TopicIdentifier("topic-1"),
                        List.of(),
                        null,
                        GameStatus.IN_PROGRESS,
                        null,
                        null,
                        null,
                        Instant.parse("2026-12-01T10:00:00Z"),
                        null,
                        null,
                        null,
                        List.of()))));

        MvcResult result = mockMvc.perform(get("/api/games/active"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].gameId").value("game-1"))
                .andExpect(jsonPath("$[0].version").value(3));
    }
}
