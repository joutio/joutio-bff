package com.joutio.bff.catalog.application.service;

import com.joutio.bff.session.TestSessions;
import com.fasterxml.jackson.databind.util.RawValue;
import com.joutio.axon.grpc.BusSerializer;
import com.joutio.bff.catalog.application.service.TestQueries.GetScoreQuery;
import com.joutio.bff.catalog.application.service.TestQueries.ScoreResponse;
import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import com.joutio.bff.catalog.domain.model.QueryValue;
import com.joutio.bff.shared.domain.exception.BffError;
import org.axonframework.queryhandling.GenericQueryResponseMessage;
import org.axonframework.queryhandling.QueryBus;
import org.axonframework.queryhandling.QueryExecutionException;
import org.axonframework.queryhandling.QueryMessage;
import org.axonframework.queryhandling.QueryResponseMessage;
import org.axonframework.serialization.json.JacksonSerializer;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class QueryServiceTest {

    private final QueryBus bus = mock(QueryBus.class);
    private final QueryService queries = new QueryService(List.of(TestQueries.score()),
            TestQueries.bus(bus, new BusSerializer(JacksonSerializer.defaultSerializer())));

    @Test
    void resolves_exact_destinations_only() {
        assertThat(queries.resolve("/topic/queries/score/u1"))
                .hasValueSatisfying(target -> {
                    assertThat(target.source()).isInstanceOf(SubscribableQueryDeclaration.class);
                    assertThat(target.key()).isEqualTo("u1");
                    assertThat(target.destination()).isEqualTo("/topic/queries/score/u1");
                });
        assertThat(queries.resolve("/topic/queries/score/")).isEmpty();
        assertThat(queries.resolve("/topic/queries/score/u1/more")).isEmpty();
        assertThat(queries.resolve("/topic/queries/unknown/u1")).isEmpty();
        assertThat(queries.resolve("/topic/games/g1")).isEmpty();
    }

    @Test
    void rejects_two_queries_with_the_same_name() {
        assertThatThrownBy(() -> new QueryService(List.of(TestQueries.score(), TestQueries.score()),
                TestQueries.bus(bus, new BusSerializer(JacksonSerializer.defaultSerializer()))))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void reads_the_current_record_as_json() throws Exception {
        answer(new GenericQueryResponseMessage<>(new ScoreResponse("u1", 120, 7)));

        assertThat(queries.read("score", "u1", TestSessions.player("u1")).get()).isEqualTo(new QueryValue<>("score", "u1", 7,
                new RawValue("{\"userId\":\"u1\",\"points\":120,\"version\":7}")));
    }

    @Test
    void an_absent_value_is_not_found() {
        answer(new GenericQueryResponseMessage<>(ScoreResponse.class, (ScoreResponse) null));

        assertThatThrownBy(() -> queries.read("score", "u1", TestSessions.player("u1")).get())
                .isInstanceOf(ExecutionException.class)
                .cause().is(problem(BffError.QUERY_VALUE_NOT_FOUND));
    }

    @Test
    void a_refusal_of_the_owner_service_is_passed_on() {
        QueryExecutionException refusal = new QueryExecutionException("score hidden", null);
        answer(new GenericQueryResponseMessage<>(ScoreResponse.class, refusal));

        assertThatThrownBy(() -> queries.read("score", "u1", TestSessions.player("u1")).get())
                .isInstanceOf(ExecutionException.class)
                .hasCause(refusal);
    }

    @Test
    void refuses_unknown_queries_and_other_players_without_querying() {
        assertThatThrownBy(() -> queries.read("unknown", "u1", TestSessions.player("u1")).get())
                .cause().is(problem(BffError.UNKNOWN_QUERY));
        assertThatThrownBy(() -> queries.read("score", "u1", TestSessions.player("u2")).get())
                .cause().is(problem(BffError.QUERY_FORBIDDEN));
        verifyNoInteractions(bus);
    }

    @SuppressWarnings("unchecked")
    private void answer(QueryResponseMessage<ScoreResponse> response) {
        when(bus.query(argThat((QueryMessage<Object, Object> query) ->
                query.getPayload().equals(new GetScoreQuery("u1")))))
                .thenReturn((CompletableFuture) CompletableFuture.completedFuture(response));
    }
}
