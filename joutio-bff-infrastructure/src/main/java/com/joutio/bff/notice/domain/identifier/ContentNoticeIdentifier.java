package com.joutio.bff.notice.domain.identifier;

import org.jmolecules.ddd.types.Identifier;

import java.util.Objects;
import java.util.UUID;

/** Identifiant d'une notification de contenu, rappelé au notifiant dans tout échange. */
public record ContentNoticeIdentifier(UUID value) implements Identifier {

    public ContentNoticeIdentifier {
        Objects.requireNonNull(value, "value");
    }

    public static ContentNoticeIdentifier random() {
        return new ContentNoticeIdentifier(UUID.randomUUID());
    }
}
