package com.joutio.bff.application.query;

import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.messaging.responsetypes.ResponseType;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Flux d'un agrégat (duel, salle, ticket) : l'historique {@link EventEnvelope} en résultat initial, puis chaque
 * événement, versionné par son {@code sequenceNumber}. Le message garde le contrat de la destination
 * ({@code EventEnvelopeResponse} sur {@code /topic/games/{id}}…). Hors du périmètre de l'ADR 0002 (§ 6) : le client
 * relit l'historique par REST et dédoublonne par séquence ; un nouvel abonné ne reçoit que le dernier événement.
 */
public abstract class AggregateStream implements QuerySource<List<EventEnvelope>, EventEnvelope> {

    private static final ResponseType<List<EventEnvelope>> HISTORY =
            QueryResponseTypes.multipleInstancesOf(EventEnvelope.class);
    private static final ResponseType<EventEnvelope> EVENT = QueryResponseTypes.instanceOf(EventEnvelope.class);

    private final String destinationPrefix;

    protected AggregateStream(String destinationPrefix) {
        this.destinationPrefix = destinationPrefix;
    }

    @Override
    public final String destinationPrefix() {
        return destinationPrefix;
    }

    @Override
    public final ResponseType<List<EventEnvelope>> initialResponseType() {
        return HISTORY;
    }

    @Override
    public final ResponseType<EventEnvelope> updateResponseType() {
        return EVENT;
    }

    @Override
    public final List<Outgoing> initial(String key, List<EventEnvelope> history) {
        return history == null ? List.of() : history.stream().map(event -> update(key, event)).toList();
    }

    @Override
    public final Outgoing update(String key, EventEnvelope event) {
        return new Outgoing(event.sequenceNumber(), true, message(key, event));
    }

    /** Message STOMP d'un événement, ou {@code null} pour ne rien pousser. */
    protected abstract CompletableFuture<?> message(String key, EventEnvelope event);
}
