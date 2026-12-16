package com.joutio.bff.session.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Objects;

/**
 * Un canal de présence : une destination STOMP finissant par {@value #SUFFIX}, à laquelle le client reste abonné tant
 * qu'un écran est ouvert ({@code /topic/rooms/{id}/presence}, {@code /topic/matchmaking/tickets/{id}/presence}).
 */
public record PresenceChannel(String destination) implements ValueObject {

    private static final String SUFFIX = "/presence";

    public PresenceChannel {
        Objects.requireNonNull(destination, "destination");
        if (!isPresence(destination)) {
            throw BffError.INVALID_REQUEST_PARAMETER.problem("Not a presence channel: " + destination);
        }
    }

    /** La destination est un canal de présence. */
    public static boolean isPresence(String destination) {
        return destination.endsWith(SUFFIX);
    }
}
