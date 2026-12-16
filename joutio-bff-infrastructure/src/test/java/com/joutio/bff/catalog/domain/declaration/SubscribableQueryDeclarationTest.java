package com.joutio.bff.catalog.domain.declaration;

import com.joutio.bff.catalog.application.service.TestQueries;
import com.joutio.bff.catalog.application.service.TestQueries.GetScoreQuery;
import com.joutio.bff.catalog.application.service.TestQueries.ScoreResponse;
import com.joutio.bff.session.TestSessions;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** La déclaration d'une ressource ne porte que son identité, sa requête, son type de réponse et sa règle d'accès. */
class SubscribableQueryDeclarationTest {

    private final SubscribableQueryDeclaration<ScoreResponse> score = TestQueries.score();

    @Test
    void declares_its_destination_query_and_access() {
        assertThat(score.destinationPrefix()).isEqualTo("/topic/queries/score/");
        assertThat(score.query("u1")).isEqualTo(new GetScoreQuery("u1"));
        assertThat(score.responseType()).isEqualTo(ScoreResponse.class);
        assertThat(score.canSubscribe(TestSessions.player("u1"), "u1")).isTrue();
        assertThat(score.canSubscribe(TestSessions.player("u2"), "u1")).isFalse();
    }

    @Test
    void is_closed_to_everyone_until_its_access_is_declared() {
        SubscribableQueryDeclaration<ScoreResponse> closed = SubscribableQueryDeclaration.of("score", GetScoreQuery::new, ScoreResponse.class);

        assertThat(closed.canSubscribe(TestSessions.player("u1"), "u1")).isFalse();
    }

    @Test
    void rejects_a_name_that_would_break_the_destination() {
        assertThatThrownBy(() -> SubscribableQueryDeclaration.of("a/b", GetScoreQuery::new, ScoreResponse.class))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
