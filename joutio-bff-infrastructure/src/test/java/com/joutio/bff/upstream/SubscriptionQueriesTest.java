package com.joutio.bff.upstream;

import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.DefaultSubscriptionQueryResult;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Une ressource tout juste créée est attendue le temps de sa projection, l'abonnement fermé ensuite. */
@SuppressWarnings("unchecked")
class SubscriptionQueriesTest {

    private static final String QUERY = "get-room-r1";
    private static final Duration GRACE = Duration.ofMillis(300);

    private final QueryGateway queries = mock(QueryGateway.class);
    private final Sinks.Many<String> updates = Sinks.many().unicast().onBackpressureBuffer();
    private final AtomicBoolean cancelled = new AtomicBoolean();

    private void serves(Mono<String> initial) {
        when(queries.subscriptionQuery(eq(QUERY), any(ResponseType.class), any(ResponseType.class)))
                .thenAnswer(_ -> new DefaultSubscriptionQueryResult<>(initial, updates.asFlux(),
                        () -> cancelled.compareAndSet(false, true)));
    }

    @Test
    void a_resource_already_projected_is_returned_at_once() throws Exception {
        serves(Mono.just("room"));

        assertThat(SubscriptionQueries.projected(queries, QUERY, String.class, GRACE).get(1, TimeUnit.SECONDS))
                .isEqualTo("room");
        assertThat(cancelled).isTrue();
    }

    @Test
    void a_resource_not_yet_projected_is_returned_once_its_projection_writes_it() throws Exception {
        serves(Mono.empty());

        CompletableFuture<String> projected = SubscriptionQueries.projected(queries, QUERY, String.class, GRACE);
        assertThat(projected).isNotDone();

        updates.tryEmitNext("room");
        assertThat(projected.get(1, TimeUnit.SECONDS)).isEqualTo("room");
        assertThat(cancelled).isTrue();
    }

    @Test
    void a_resource_still_unknown_after_the_grace_is_null() throws Exception {
        serves(Mono.empty());

        assertThat(SubscriptionQueries.projected(queries, QUERY, String.class, GRACE).get(1, TimeUnit.SECONDS)).isNull();
        assertThat(cancelled).isTrue();
    }
}
