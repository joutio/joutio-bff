package com.joutio.bff.application.query;

import com.joutio.axon.grpc.query.RawJson;
import com.joutio.bff.application.query.TestQueries.GetScoreQuery;
import com.joutio.bff.application.query.TestQueries.ScoreResponse;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QueryTest {

    private final Query<ScoreResponse> score = TestQueries.score();

    @Test
    void declares_its_destination_query_and_access() {
        assertThat(score.destinationPrefix()).isEqualTo("/topic/queries/score/");
        assertThat(score.query("u1")).isEqualTo(new GetScoreQuery("u1"));
        assertThat(score.canSubscribe("u1", "u1")).isTrue();
        assertThat(score.canSubscribe("u2", "u1")).isFalse();
        assertThat(score.canSubscribe(null, "u1")).isFalse();
    }

    @Test
    void is_closed_to_everyone_until_its_access_is_declared() {
        Query<ScoreResponse> closed = Query.of("score", GetScoreQuery::new, ScoreResponse.class);

        assertThat(closed.canSubscribe("u1", "u1")).isFalse();
    }

    @Test
    void rejects_a_name_that_would_break_the_destination() {
        assertThatThrownBy(() -> Query.of("a/b", GetScoreQuery::new, ScoreResponse.class))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void versions_a_value_and_its_deletion() {
        RawJson response = new RawJson("{\"userId\":\"u1\",\"points\":120,\"version\":7}");

        assertThat(score.value("u1", response)).isEqualTo(new QueryValue<>("score", "u1", 7, response));
        assertThat(score.deleted("u1", 7)).isEqualTo(new QueryValue<>("score", "u1", 8, null));
    }
}
