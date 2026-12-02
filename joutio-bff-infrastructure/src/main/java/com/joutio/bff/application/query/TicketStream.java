package com.joutio.bff.application.query;

import com.joutio.bff.infrastructure.in.api.response.EventEnvelopeResponse;
import com.joutio.bff.infrastructure.out.messaging.mapper.MatchmakingEventResponseMapper;
import com.joutio.matchmaking.domain.event.MatchmakingEvent;
import com.joutio.matchmaking.domain.query.MatchmakingQuery.GetMatchmakingEventsQuery;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/**
 * Flux d'un ticket d'appariement public, {@code /topic/matchmaking/tickets/{ticketId}} : historique puis chaque
 * événement, émis par matchmaking au commit ({@code LiveStreamHandler}). {@code MATCHED} porte l'id de l'adversaire :
 * le client compose sa carte avec ses ressources. Accès : tout joueur connecté, l'identifiant du ticket
 * n'étant connu que de son joueur.
 */
@Component
public class TicketStream extends AggregateStream {

    public static final String DESTINATION_PREFIX = "/topic/matchmaking/tickets/";

    public TicketStream() {
        super(DESTINATION_PREFIX);
    }

    @Override
    public boolean canSubscribe(String userId, String key) {
        return userId != null;
    }

    @Override
    public Object query(String key) {
        return new GetMatchmakingEventsQuery(key);
    }

    @Override
    protected CompletableFuture<EventEnvelopeResponse> message(String key, EventEnvelope event) {
        if (!(event.payload() instanceof MatchmakingEvent domainEvent)) {
            return CompletableFuture.completedFuture(null);
        }
        return MatchmakingEventResponseMapper.toResponse(domainEvent)
                .map(response -> EventEnvelopeResponse.of(event.aggregateId(), event.sequenceNumber(),
                        event.timestamp(), response.type().name(), response))
                .map(CompletableFuture::completedFuture)
                .orElse(CompletableFuture.completedFuture(null));
    }
}
