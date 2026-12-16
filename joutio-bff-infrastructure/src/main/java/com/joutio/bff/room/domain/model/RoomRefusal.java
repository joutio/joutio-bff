package com.joutio.bff.room.domain.model;

import com.joutio.microservice.core.domain.exception.BaseProblem;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.CompletionException;

/** Le refus d'entrée dans une salle, poussé au joueur : type, titre et détail du problème (RFC 7807). */
public record RoomRefusal(@Nullable String type, @Nullable String title, @Nullable String detail) implements ValueObject {

    private static final String ROOM_NOT_FOUND = "urn:joutio:room:notFound";
    private static final String PRESENCE_FAILED = "urn:joutio:room:presenceFailed";

    /** Le refus d'un échec d'entrée : le problème du BFF ou d'un service, sinon une présence indisponible. */
    public static RoomRefusal of(Throwable failure) {
        Throwable cause = failure;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof BaseProblem problem) {
            return new RoomRefusal(problem.getType(), problem.getTitle(), problem.getDetail());
        }
        return new RoomRefusal(PRESENCE_FAILED, "Présence indisponible", cause.getMessage());
    }

    /** La salle est inconnue : supprimée, ou pas encore projetée après sa création. */
    public boolean roomNotFound() {
        return ROOM_NOT_FOUND.equals(type);
    }
}
