package com.joutio.bff.catalog.infrastructure.in.api;

import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.catalog.domain.model.QueryValue;
import com.joutio.bff.catalog.application.port.in.ReadQueryUseCase;
import com.joutio.bff.catalog.application.port.in.RunReadUseCase;
import com.joutio.bff.session.TestSessions;
import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.bff.shared.infrastructure.in.api.TestSecurity;
import jakarta.validation.Validation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class QueryControllerTest {

    record TopicRequest(String topicId) {
    }

    private static final SessionPlayer PLAYER = TestSessions.player("user-1");

    private final ReadQueryUseCase queries = mock(ReadQueryUseCase.class);
    private final RunReadUseCase reads = mock(RunReadUseCase.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new QueryController(queries,
                reads,
                new ReadParamsBinder(Validation.buildDefaultValidatorFactory().getValidator())))
                .setCustomArgumentResolvers(TestSessions.resolver()).build();
        TestSecurity.authenticate("user-1");
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void reads_the_current_value_for_the_current_player() throws Exception {
        when(queries.read("score", "user-1", TestSessions.player("user-1")))
                .thenReturn(CompletableFuture.completedFuture(
                        new QueryValue<>("score", "user-1", 7, Map.of("points", 120))));

        MvcResult result = mockMvc.perform(get("/api/queries/score/user-1"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.query").value("score"))
                .andExpect(jsonPath("$.key").value("user-1"))
                .andExpect(jsonPath("$.version").value(7))
                .andExpect(jsonPath("$.payload.points").value(120));
    }

    @Test
    void answers_a_one_shot_read_with_its_result() throws Exception {
        QueryDeclaration<TopicRequest> completion = read("topic-completion");
        when(reads.run(completion, PLAYER, new TopicRequest("t1"))).thenReturn(CompletableFuture.completedFuture(12));

        MvcResult result = mockMvc.perform(get("/api/queries/topic-completion").param("topicId", "t1"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(content().string("12"));
    }

    @Test
    void answers_no_content_when_there_is_nothing_to_read() throws Exception {
        QueryDeclaration<TopicRequest> rank = read("topic-rank");
        when(reads.run(rank, PLAYER, new TopicRequest("t1"))).thenReturn(CompletableFuture.completedFuture(null));

        MvcResult result = mockMvc.perform(get("/api/queries/topic-rank").param("topicId", "t1"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result)).andExpect(status().isNoContent());
    }

    private QueryDeclaration<TopicRequest> read(String name) {
        QueryDeclaration<TopicRequest> read = QueryDeclaration.one(name, TopicRequest.class, Integer.class)
                .prepared((_, _) -> CompletableFuture.completedFuture(null));
        doReturn(read).when(reads).read(name, PLAYER);
        return read;
    }
}
