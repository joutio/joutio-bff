package com.joutio.bff.catalog.infrastructure.in.api.response;

import com.fasterxml.jackson.databind.util.RawValue;
import org.jspecify.annotations.Nullable;

/**
 * La valeur d'une ressource en réponse REST : le payload est écrit tel quel par Jackson à partir du JSON brut relayé du
 * service propriétaire.
 */
public record QueryValueResponse(String query, String key, long version, @Nullable RawValue payload) {

    public static QueryValueResponse of(String query, String key, long version, @Nullable String payloadJson) {
        return new QueryValueResponse(query, key, version,
                payloadJson == null ? null : new RawValue(payloadJson));
    }
}
