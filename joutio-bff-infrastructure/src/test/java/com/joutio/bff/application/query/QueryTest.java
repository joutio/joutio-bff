package com.joutio.bff.application.query;

import com.joutio.bff.application.query.TestQueries.GetScoreQuery;
import com.joutio.bff.application.query.TestQueries.ScoreEventResponse;
import com.joutio.bff.application.query.TestQueries.ScoreResponse;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QueryTest {

    private static final Instant AT = Instant.parse("2026-11-26T10:00:00Z");

    private final Query<ScoreResponse, ScoreEventResponse> score = TestQueries.score();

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
        Query<ScoreResponse, ScoreEventResponse> closed = Query.events("score", GetScoreQuery::new, ScoreResponse.class,
                ScoreResponse::version, ScoreEventResponse.class);

        assertThat(closed.canSubscribe("u1", "u1")).isFalse();
    }

    @Test
    void rejects_a_name_that_would_break_the_destination() {
        assertThatThrownBy(() -> Query.events("a/b", GetScoreQuery::new, ScoreResponse.class, ScoreResponse::version,
                ScoreEventResponse.class)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void relays_the_response_as_a_complete_value() {
        ScoreResponse response = new ScoreResponse("u1", 120, 7);

        var outgoing = score.initial("u1", response);

        assertThat(outgoing).singleElement().satisfies(message -> {
            assertThat(message.version()).isEqualTo(7);
            assertThat(message.replaces()).isTrue();
            assertThat(message.message().join()).isEqualTo(new QueryValue<>("score", "u1", 7, response));
        });
        assertThat(score.initial("u1", null)).isEmpty();
    }

    @Test
    void relays_each_public_event_as_is_with_its_type() {
        var event = new ScoreEventResponse.PointsScored(10);

        var outgoing = score.update("u1", EventEnvelope.of("u1", 8, AT, event));

        assertThat(outgoing.version()).isEqualTo(8);
        assertThat(outgoing.replaces()).isFalse();
        assertThat(outgoing.message().join()).isEqualTo(new QueryEvent("score", "u1", 8, "PointsScored", event));
    }

    @Test
    void pushes_nothing_for_an_event_outside_its_contract() {
        assertThat(score.update("u1", EventEnvelope.of("u1", 9, AT, "internal")).message().join()).isNull();
    }
}
