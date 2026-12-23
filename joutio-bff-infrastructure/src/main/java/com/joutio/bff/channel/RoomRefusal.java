package com.joutio.bff.channel;

import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.microservice.core.domain.exception.BaseProblem;
import org.axonframework.messaging.HandlerExecutionException;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletionException;

/** Le refus d'entrée dans une salle, poussé au joueur : type, titre et détail du problème (RFC 7807). */
public record RoomRefusal(@Nullable String type, @Nullable String title, @Nullable String detail) {

    private static final String ROOM_NOT_FOUND = "urn:joutio:room:notFound";
    private static final String PRESENCE_FAILED = "urn:joutio:room:presenceFailed";

    /** La salle reste inconnue après la grâce : supprimée, ou jamais projetée. */
    static RoomRefusal roomNotFound(RoomIdentifier roomId) {
        return new RoomRefusal(ROOM_NOT_FOUND, "Salle introuvable", "La salle " + roomId.value() + " n'existe pas");
    }

    /**
     * Le refus d'un échec d'entrée : le problème de matchmaking, relu depuis les détails du bus, ou un problème local ;
     * sinon, une présence indisponible.
     */
    static RoomRefusal of(Throwable failure) {
        Throwable cause = failure;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof HandlerExecutionException remote
                && remote.getDetails().orElse(null) instanceof Map<?, ?> details) {
            return new RoomRefusal(
                    Objects.toString(details.get("type"), null),
                    Objects.toString(details.get("title"), null),
                    Objects.toString(details.get("detail"), null));
        }
        if (cause instanceof BaseProblem problem) {
            return new RoomRefusal(problem.getType(), problem.getTitle(), problem.getDetail());
        }
        return new RoomRefusal(PRESENCE_FAILED, "Présence indisponible", cause.getMessage());
    }
}
