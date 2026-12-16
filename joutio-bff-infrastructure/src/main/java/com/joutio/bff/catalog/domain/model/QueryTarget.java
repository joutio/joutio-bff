package com.joutio.bff.catalog.domain.model;

import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import org.jmolecules.ddd.types.ValueObject;

/** Une ressource du catalogue et sa clé, résolues depuis une destination STOMP. */
public record QueryTarget(SubscribableQueryDeclaration<?> source, String key) implements ValueObject {

    /** La destination exacte : préfixe de la ressource, puis la clé. */
    public String destination() {
        return source.destinationPrefix() + key;
    }
}
