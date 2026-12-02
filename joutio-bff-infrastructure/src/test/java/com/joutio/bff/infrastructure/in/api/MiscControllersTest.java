package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.SuggestionService;
import com.joutio.bff.application.TopicListService;
import com.joutio.bff.infrastructure.in.api.response.TopicCategoryView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MiscControllersTest {

    private static final String USER_ID = "user-1";

    private final SuggestionService suggestionService = mock(SuggestionService.class);
    private final TopicListService topicViewService = mock(TopicListService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                new ClockController(),
                new SuggestionController(suggestionService),
                new TopicCategoryController(topicViewService)).build();
        TestSecurity.authenticate(USER_ID);
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void clock_returns_server_time() throws Exception {
        mockMvc.perform(get("/api/clock"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.epochMillis").isNumber());
    }

    @Test
    void suggestions_return_list() throws Exception {
        when(suggestionService.suggest("pok", 5))
                .thenReturn(CompletableFuture.completedFuture(
                        new SuggestionService.Suggestions(List.of("topic-1"), List.of())));

        MvcResult result = mockMvc.perform(get("/api/suggestions").param("q", "pok").param("limit", "5"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topicIds[0]").value("topic-1"));
    }

    @Test
    void topic_categories_return_labels() throws Exception {
        when(topicViewService.categories())
                .thenReturn(List.of(new TopicCategoryView("GAMES", "Jeux")));

        mockMvc.perform(get("/api/topic-categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].category").value("GAMES"))
                .andExpect(jsonPath("$[0].label").value("Jeux"));
    }
}
