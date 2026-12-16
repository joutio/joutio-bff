package com.joutio.bff.notice.domain.model;

import org.jmolecules.ddd.types.ValueObject;

/** Adresse IP d'où part une notification ; elle ne sert qu'à limiter les envois. */
public record ClientAddress(String value) implements ValueObject {

    public static final ClientAddress UNKNOWN = new ClientAddress("unknown");

    public ClientAddress {
        value = ContentNoticeRules.required(value, "clientAddress");
    }
}
