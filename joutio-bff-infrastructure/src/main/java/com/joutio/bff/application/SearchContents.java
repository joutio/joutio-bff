package com.joutio.bff.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Le contenu d'une {@link SearchResponse} lue par le BFF pour préparer une donnée : le bus distribué le livre en
 * {@code LinkedHashMap}, re-matérialisé ici dans son record ({@code docs/backend/conventions.md}). Une liste relayée
 * telle quelle au client n'en a pas besoin.
 */
@Component
public class SearchContents {

    private final ObjectMapper objectMapper;

    public SearchContents(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public <T> List<T> of(SearchResponse<?> response, Class<T> type) {
        return response.content()
                .stream()
                .map(item -> materialized(item, type))
                .toList();
    }

    /** Le bus local livre déjà le record ; le bus distribué, une map. */
    private <T> T materialized(Object item, Class<T> type) {
        if (type.isInstance(item)) {
            return type.cast(item);
        }
        return objectMapper.convertValue(item, type);
    }
}
