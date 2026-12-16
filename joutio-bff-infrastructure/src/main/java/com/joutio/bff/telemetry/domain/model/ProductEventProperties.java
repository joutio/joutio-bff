package com.joutio.bff.telemetry.domain.model;

import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/** Propriétés d'un événement produit : quelques clés bornées, sans clé ni valeur nulle. */
public record ProductEventProperties(Map<String, String> values) implements ValueObject {

    public static final ProductEventProperties NONE = new ProductEventProperties(Map.of());

    public ProductEventProperties {
        Map<String, String> present = new LinkedHashMap<>();
        if (values != null) {
            values.forEach((key, value) -> {
                if (key != null && value != null) {
                    present.put(key, value);
                }
            });
        }
        values = Map.copyOf(present);
    }

    public @Nullable String get(String key) {
        return values.get(key);
    }
}
