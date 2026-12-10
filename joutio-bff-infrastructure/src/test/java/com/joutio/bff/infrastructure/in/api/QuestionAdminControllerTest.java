package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.AdminReads;
import com.joutio.bff.infrastructure.in.api.problem.BffProblemExceptionHandler;
import com.joutio.bff.application.AdminReads.QuestionSort;
import com.joutio.bff.application.AdminReads.ReportQueue;
import com.joutio.bff.application.AdminReads.ReportSort;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.theme.domain.query.QuestionReportStats;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class QuestionAdminControllerTest {

    private final AdminReads adminReads = mock(AdminReads.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new QuestionAdminController(adminReads))
                .setControllerAdvice(new BffProblemExceptionHandler())
                .build();
        TestSecurity.authenticate("admin-1");
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void reported_questions_relay_the_page_of_theme() throws Exception {
        when(adminReads.reportedQuestions(eq(ReportQueue.OPEN), isNull(), isNull(), eq(ReportSort.RECENT_REPORT),
                eq(0), eq(20)))
                .thenReturn(CompletableFuture.completedFuture(
                        new SearchResponse<>(List.of(), 0, 20, 0, 0, List.of(), true, true, true)));

        MvcResult result = mockMvc.perform(get("/api/admin/question-reports"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void summary_relays_the_stats_of_theme() throws Exception {
        when(adminReads.questionReportStats())
                .thenReturn(CompletableFuture.completedFuture(new QuestionReportStats(3, 2, 1, 1)));

        MvcResult result = mockMvc.perform(get("/api/admin/question-reports/summary"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openReports").value(3))
                .andExpect(jsonPath("$.suspendedQuestions").value(1));
    }

    @Test
    void page_size_is_capped() throws Exception {
        when(adminReads.questions(any(), any(), any(), any(), eq(false), eq(QuestionSort.RECENT_UPDATED), eq(0), eq(100)))
                .thenReturn(CompletableFuture.completedFuture(
                        new SearchResponse<>(List.of(), 0, 100, 0, 0, List.of(), true, true, true)));

        MvcResult result = mockMvc.perform(get("/api/admin/questions").param("size", "500"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result)).andExpect(status().isOk());
    }
}
