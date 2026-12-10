package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.TopicAuthoringService;
import com.joutio.bff.application.TopicListService;
import com.joutio.bff.application.TopicReads;
import com.joutio.bff.infrastructure.in.api.problem.BffProblemExceptionHandler;
import com.joutio.bff.infrastructure.in.api.request.LeaderboardPeriod;
import com.joutio.bff.application.LeaderboardScope;
import com.joutio.bff.application.TopicListService.TopicSort;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import java.time.YearMonth;
import com.joutio.theme.domain.model.TopicCategory;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TopicControllerTest {

    private static final String USER_ID = "user-1";

    private final TopicListService topicViewService = mock(TopicListService.class);
    private final TopicReads topicReads = mock(TopicReads.class);
    private final TopicAuthoringService topicAuthoringService = mock(TopicAuthoringService.class);
    private final CommandGateway commandGateway = mock(CommandGateway.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new TopicController(topicViewService, topicReads, topicAuthoringService))
                .setControllerAdvice(new BffProblemExceptionHandler())
                .build();
        TestSecurity.authenticate(USER_ID);
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void list_uses_default_pagination() throws Exception {
        when(topicViewService.list(eq(USER_ID), isNull(), isNull(), eq(false), eq(TopicSort.POPULAR), eq(0), eq(24)))
                .thenReturn(CompletableFuture.completedFuture(
                        new SearchResponse<>(List.of(), 0, 24, 0, 0, List.of(), true, true, true)));

        MvcResult result = mockMvc.perform(get("/api/topics"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }


    @Test
    void recommended_relays_interests_exclusions_and_per_category() throws Exception {
        when(topicViewService.recommended(List.of(TopicCategory.HISTORY, TopicCategory.SCIENCE), List.of("t9"), 3))
                .thenReturn(CompletableFuture.completedFuture(List.of()));

        MvcResult result = mockMvc.perform(get("/api/topics/recommended")
                        .param("interests", "HISTORY,SCIENCE").param("exclude", "t9"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result)).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
    }

    @Test
    void recommended_rejects_more_than_three_interests() throws Exception {
        mockMvc.perform(get("/api/topics/recommended").param("interests", "HISTORY,SCIENCE,MOVIES,SPORTS"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:joutio:bff:profile:invalidInterests"));
    }

    @Test
    void leaderboard_passes_requested_month() throws Exception {
        when(topicReads.board(eq(USER_ID), eq("topic-1"), eq(LeaderboardPeriod.MONTHLY),
                eq(YearMonth.of(2026, 8)), eq(LeaderboardScope.WORLD), eq(0), eq(25)))
                .thenReturn(CompletableFuture.completedFuture(new TopicReads.Board(
                        new SearchResponse<>(List.of(), 0, 25, 0, 0, List.of(), true, true, true), null)));

        MvcResult result = mockMvc.perform(get("/api/topics/topic-1/leaderboard")
                        .param("period", "MONTHLY")
                        .param("month", "2026-08"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(0));

        verify(topicReads).board(USER_ID, "topic-1", LeaderboardPeriod.MONTHLY,
                YearMonth.of(2026, 8), LeaderboardScope.WORLD, 0, 25);
    }

}
