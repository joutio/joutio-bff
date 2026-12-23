package com.joutio.bff.upstream;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicQuery;
import com.joutio.theme.domain.query.WorkshopTopic;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.DefaultSubscriptionQueryResult;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Un sujet tout juste créé est attendu dans l'atelier de son créateur, l'abonnement ouvert avant la commande. */
@SuppressWarnings("unchecked")
class TopicReadsTest {

    private static final UserIdentifier CREATOR = new UserIdentifier("me");
    private static final TopicIdentifier TOPIC = new TopicIdentifier("t1");
    private static final Duration GRACE = Duration.ofMillis(300);

    private final QueryGateway queries = mock(QueryGateway.class);
    private final Sinks.Many<TopicIdentifier> updates = Sinks.many().unicast().onBackpressureBuffer();
    private final AtomicBoolean cancelled = new AtomicBoolean();
    private final TopicReads reads = new TopicReads(queries, GRACE);

    private void serves(List<WorkshopTopic> initial) {
        SearchResponse<WorkshopTopic> page = new SearchResponse<>(initial, 0, 1, initial.size(), 1, List.of(), true,
                true, initial.isEmpty());
        when(queries.subscriptionQuery(any(TopicQuery.SearchWorkshopTopicsQuery.class), any(ResponseType.class),
                any(ResponseType.class)))
                .thenAnswer(_ -> new DefaultSubscriptionQueryResult<>(Mono.just(page), updates.asFlux(),
                        () -> cancelled.compareAndSet(false, true)));
    }

    private static WorkshopTopic workshopTopic(TopicIdentifier topicId) {
        Topic topic = mock(Topic.class);
        when(topic.topicId()).thenReturn(topicId);
        WorkshopTopic workshop = mock(WorkshopTopic.class);
        when(workshop.topic()).thenReturn(topic);
        return workshop;
    }

    @Test
    void the_creation_answers_once_the_workshop_receives_the_topic() throws Exception {
        serves(List.of());
        CompletableFuture<Void> created = reads.createdWorkshopTopic(CREATOR, TOPIC)
                .after(CompletableFuture.completedFuture(null));

        updates.tryEmitNext(new TopicIdentifier("other"));
        assertThat(created).isNotDone();

        updates.tryEmitNext(TOPIC);
        created.get(1, TimeUnit.SECONDS);
        assertThat(cancelled).isTrue();
    }

    @Test
    void a_topic_already_in_the_workshop_answers_at_once() throws Exception {
        serves(List.of(workshopTopic(TOPIC)));

        reads.createdWorkshopTopic(CREATOR, TOPIC).after(CompletableFuture.completedFuture(null)).get(1, TimeUnit.SECONDS);
        assertThat(cancelled).isTrue();
    }

    @Test
    void the_creation_answers_after_the_grace_without_projection() throws Exception {
        serves(List.of());

        reads.createdWorkshopTopic(CREATOR, TOPIC).after(CompletableFuture.completedFuture(null)).get(1, TimeUnit.SECONDS);
        assertThat(cancelled).isTrue();
    }

    @Test
    void a_refused_creation_closes_the_subscription() {
        serves(List.of());

        CompletableFuture<Void> created = reads.createdWorkshopTopic(CREATOR, TOPIC)
                .after(CompletableFuture.failedFuture(new IllegalStateException("refused")));

        assertThat(created).isCompletedExceptionally();
        assertThat(cancelled).isTrue();
    }
}
