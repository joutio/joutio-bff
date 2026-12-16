package com.joutio.bff.notice.domain.model;

import org.jmolecules.ddd.types.ValueObject;

/** Qui notifie : nom, adresse de contact et qualité (LCEN art. 6-I-5). */
public record Notifier(String name, String email, NotifierQuality quality) implements ValueObject {

    public Notifier {
        name = ContentNoticeRules.required(name, "name");
        email = ContentNoticeRules.required(email, "email");
        ContentNoticeRules.present(quality, "quality");
    }
}
