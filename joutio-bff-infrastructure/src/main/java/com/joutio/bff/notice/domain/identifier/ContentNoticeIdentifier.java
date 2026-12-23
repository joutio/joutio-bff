package com.joutio.bff.notice.domain.identifier;

import com.joutio.microservice.core.domain.exception.IdentifierProblems.InvalidIdentifierProblem;
import org.jmolecules.ddd.types.Identifier;

import java.util.UUID;
import org.jspecify.annotations.NonNull;

/** Identifiant d'une notification de contenu, rappelé au notifiant dans tout échange. */
public record ContentNoticeIdentifier(UUID value) implements Identifier {

    public ContentNoticeIdentifier {
        if (value == null) {
            throw new InvalidIdentifierProblem(ContentNoticeIdentifier.class);
        }
    }

    public static ContentNoticeIdentifier random() {
        return new ContentNoticeIdentifier(UUID.randomUUID());
    }

    @NonNull
    @Override
    public String toString() {
        return value.toString();
    }
}
