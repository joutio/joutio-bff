package com.joutio.bff.catalog.domain.declaration;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;

import java.io.IOException;

/**
 * Lit le champ {@code version} d'une valeur de ressource en JSON brut (flux Jackson, sans parser le reste ni lier le
 * record) : le pont et la lecture REST en ont besoin pour {@link QueryValue#version()}.
 */
final class RawJsonVersion {

    private static final JsonFactory JSON = new JsonFactory();

    private RawJsonVersion() {
    }

    static long of(String json) {
        if (json == null) {
            throw new IllegalArgumentException("Valeur de ressource absente");
        }
        try (JsonParser parser = JSON.createParser(json)) {
            if (parser.nextToken() != JsonToken.START_OBJECT) {
                throw new IllegalStateException("Valeur de ressource inattendue");
            }
            while (parser.nextToken() == JsonToken.FIELD_NAME) {
                String field = parser.currentName();
                JsonToken value = parser.nextToken();
                if ("version".equals(field) && value != null && value.isNumeric()) {
                    return parser.getLongValue();
                }
                if (value == JsonToken.START_OBJECT || value == JsonToken.START_ARRAY) {
                    parser.skipChildren();
                }
            }
        } catch (IOException failure) {
            throw new IllegalStateException("JSON de ressource illisible", failure);
        }
        throw new IllegalStateException("Valeur de ressource sans champ version");
    }
}
