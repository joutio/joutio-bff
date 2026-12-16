package com.joutio.bff.shared.infrastructure.in.api;

import com.joutio.bff.shared.domain.exception.BffError;
import org.axonframework.queryhandling.QueryExecutionException;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeoutException;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BffProblemExceptionHandlerTest {

    @RestController
    static class FailingController {

        @GetMapping("/quota")
        void quota() {
            throw BffError.CHALLENGE_QUOTA_EXCEEDED.problem().with("limit", 3);
        }

        @GetMapping("/forbidden")
        CompletableFuture<Void> forbidden() {
            return CompletableFuture.failedFuture(BffError.QUERY_FORBIDDEN.problem().with("query", "score"));
        }

        @GetMapping("/slow")
        CompletableFuture<Void> slow() {
            return CompletableFuture.failedFuture(new QueryExecutionException("GetScoreQuery timed out after PT5S",
                    new TimeoutException("deadline exceeded")));
        }
    }

    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new FailingController())
            .setControllerAdvice(new BffProblemExceptionHandler())
            .build();

    @Test
    void answers_with_the_status_and_the_contract_of_the_catalog_entry() throws Exception {
        mockMvc.perform(get("/quota"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.type").value("urn:joutio:bff:challenge:quotaExceeded"))
                .andExpect(jsonPath("$.title").value("Challenge quota exceeded"))
                .andExpect(jsonPath("$.context.limit").value(3));
    }

    @Test
    void unwraps_a_problem_failed_asynchronously() throws Exception {
        MvcResult result = mockMvc.perform(get("/forbidden")).andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("urn:joutio:bff:query:forbidden"))
                .andExpect(jsonPath("$.context.query").value("score"));
    }

    @Test
    void a_bus_timeout_is_an_upstream_timeout_not_an_internal_error() throws Exception {
        MvcResult result = mockMvc.perform(get("/slow")).andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.type").value("urn:joutio:bff:upstream:timeout"));
    }
}
