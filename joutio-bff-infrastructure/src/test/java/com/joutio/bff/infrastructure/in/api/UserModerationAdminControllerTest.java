package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.AdminReads;
import com.joutio.bff.infrastructure.in.api.problem.BffProblemExceptionHandler;
import com.joutio.identity.domain.model.AdminUserFilter;
import com.joutio.identity.domain.model.AdminUserPage;
import com.joutio.identity.domain.model.UserReportStats;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserModerationAdminControllerTest {

    private final AdminReads adminReads = mock(AdminReads.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new UserModerationAdminController(adminReads))
                .setControllerAdvice(new BffProblemExceptionHandler())
                .build();
        TestSecurity.authenticate("admin-1");
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void summary_relays_the_stats_of_identity() throws Exception {
        when(adminReads.userReportStats())
                .thenReturn(CompletableFuture.completedFuture(new UserReportStats(4, 2, 1)));

        MvcResult result = mockMvc.perform(get("/api/admin/user-reports/summary"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openReports").value(4))
                .andExpect(jsonPath("$.suspendedUsers").value(1));
    }

    @Test
    void catalogue_passes_the_ids_found_by_pseudonym() throws Exception {
        when(adminReads.users(eq(new AdminUserFilter(null, List.of("u1", "u2"), null, true)), eq(0), eq(20)))
                .thenReturn(CompletableFuture.completedFuture(AdminUserPage.of(List.of(), 0, 20, 0)));

        MvcResult result = mockMvc.perform(get("/api/admin/users")
                        .param("userIds", "u1", "u2")
                        .param("reportedOnly", "true"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }
}
