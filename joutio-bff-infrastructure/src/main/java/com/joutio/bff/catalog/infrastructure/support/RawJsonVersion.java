package com.joutio.bff.catalog.infrastructure.support;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;

import java.io.IOException;

/**
 * Lit le champ {@code version} d'une valeur de ressource en JSON brut (flux Jackson, sans parser le reste ni lier le
 * record) : le pont et l'adaptateur du bus en ont besoin pour la version d'une ressource.
 */
public final class RawJsonVersion {

    private static final JsonFactory JSON = new JsonFactory();

    private RawJsonVersion() {
    }

    public static long of(String json) {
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
