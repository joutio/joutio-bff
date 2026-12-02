package com.joutio.bff.application.query;

import com.joutio.bff.application.problem.BffError;
import com.joutio.bff.application.query.TestQueries.GetScoreQuery;
import com.joutio.bff.application.query.TestQueries.MatchStream;
import com.joutio.bff.application.query.TestQueries.ScoreResponse;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import static com.joutio.bff.application.problem.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class QueriesTest {

    private final QueryGateway gateway = mock(QueryGateway.class);
    private final Queries queries = new Queries(List.of(TestQueries.score(), new MatchStream()), gateway);

    @Test
    void resolves_exact_destinations_only() {
        assertThat(queries.resolve("/topic/queries/score/u1"))
                .hasValueSatisfying(target -> {
                    assertThat(target.source()).isInstanceOf(Query.class);
                    assertThat(target.key()).isEqualTo("u1");
                    assertThat(target.destination()).isEqualTo("/topic/queries/score/u1");
                });
        assertThat(queries.resolve("/topic/matches/m1")).isPresent();
        assertThat(queries.resolve("/topic/queries/score/")).isEmpty();
        assertThat(queries.resolve("/topic/queries/score/u1/more")).isEmpty();
        assertThat(queries.resolve("/topic/queries/unknown/u1")).isEmpty();
        assertThat(queries.resolve("/topic/games/g1")).isEmpty();
    }

    @Test
    void rejects_two_queries_with_the_same_name() {
        assertThatThrownBy(() -> new Queries(List.of(TestQueries.score(), TestQueries.score()), gateway))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void reads_the_current_response_as_is() throws Exception {
        ScoreResponse response = new ScoreResponse("u1", 120, 7);
        when(gateway.query(eq(new GetScoreQuery("u1")), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(response));

        assertThat(queries.read("score", "u1", "u1").get()).isEqualTo(new QueryValue<>("score", "u1", 7, response));
    }

    @Test
    @SuppressWarnings("unchecked")
    void an_absent_value_is_not_found() {
        when(gateway.query(eq(new GetScoreQuery("u1")), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        assertThatThrownBy(() -> queries.read("score", "u1", "u1").get())
                .isInstanceOf(ExecutionException.class)
                .cause().is(problem(BffError.QUERY_VALUE_NOT_FOUND));
    }

    @Test
    void refuses_unknown_queries_and_other_players_without_querying() {
        assertThatThrownBy(() -> queries.read("unknown", "u1", "u1").get())
                .cause().is(problem(BffError.UNKNOWN_QUERY));
        assertThatThrownBy(() -> queries.read("score", "u2", "u1").get())
                .cause().is(problem(BffError.QUERY_FORBIDDEN));
        verifyNoInteractions(gateway);
    }
}
