package com.joutio.bff.infrastructure.in.api;


import com.joutio.bff.application.PlayerReads;
import com.joutio.bff.infrastructure.in.api.problem.BffProblemExceptionHandler;
import com.joutio.game.domain.model.GameHistoryOutcome;
import com.joutio.game.domain.model.GameHistorySort;
import com.joutio.game.domain.model.GamePlayerType;
import com.joutio.player.domain.model.FollowDirection;
import com.joutio.player.domain.model.FollowPage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProfileControllerTest {

    private static final String USER_ID = "user-1";

    private final PlayerReads playerReads = mock(PlayerReads.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new ProfileController(playerReads))
                .setControllerAdvice(new BffProblemExceptionHandler())
                .build();
        TestSecurity.authenticate(USER_ID);
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void pseudonymAvailability_is_resolved_for_current_player() throws Exception {
        when(playerReads.pseudonymAvailability(USER_ID, "SwiftFox42"))
                .thenReturn(CompletableFuture.completedFuture(
                        new com.joutio.player.domain.model.PseudonymAvailability("SwiftFox42", true, false)));

        MvcResult result = mockMvc.perform(get("/api/profiles/pseudonym-availability").param("value", "SwiftFox42"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void games_forwards_filters_and_sort() throws Exception {
        when(playerReads.games("user-2", "topic-1", null, GamePlayerType.BOT,
                GameHistoryOutcome.WIN, GameHistorySort.SCORE, 2, 10))
                .thenReturn(CompletableFuture.completedFuture(
                        new com.joutio.game.domain.model.PlayerHistoryResponse(List.of(), 2, 10, 0, 0)));

        MvcResult result = mockMvc.perform(get("/api/profiles/user-2/games")
                        .param("topicId", "topic-1")
                        .param("opponentType", "BOT")
                        .param("outcome", "WIN")
                        .param("sort", "SCORE")
                        .param("page", "2")
                        .param("size", "10"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result)).andExpect(status().isOk());
        verify(playerReads).games("user-2", "topic-1", null, GamePlayerType.BOT,
                GameHistoryOutcome.WIN, GameHistorySort.SCORE, 2, 10);
    }

    @Test
    void headToHead_relays_the_count_of_game() throws Exception {
        when(playerReads.headToHead("user-1", "user-2")).thenReturn(CompletableFuture.completedFuture(
                new com.joutio.game.domain.model.HeadToHead(5, 3, 1, 1)));

        MvcResult result = mockMvc.perform(get("/api/profiles/user-1/head-to-head").param("against", "user-2"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.played").value(5))
                .andExpect(jsonPath("$.wins").value(3));
    }

    @Test
    void followers_relays_a_page_of_ids() throws Exception {
        when(playerReads.follows("user-2", FollowDirection.FOLLOWERS, 1, 10)).thenReturn(
                CompletableFuture.completedFuture(new FollowPage(List.of("user-3"), 1, 10, 11)));

        MvcResult result = mockMvc.perform(get("/api/profiles/user-2/followers").param("page", "1").param("size", "10"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userIds[0]").value("user-3"))
                .andExpect(jsonPath("$.total").value(11));
    }

    @Test
    void activity_rejects_a_window_longer_than_one_year() throws Exception {
        mockMvc.perform(get("/api/profiles/user-2/activity")
                        .param("from", "2024-01-01")
                        .param("to", "2026-01-31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:joutio:bff:profile:invalidActivityRange"));
    }

}
