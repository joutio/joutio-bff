package com.joutio.bff.shared.domain.model;

import com.joutio.microservice.core.domain.model.search.FilterOperator;
import com.joutio.microservice.core.domain.model.search.SortDirection;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.PageRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;

import java.util.List;

/**
 * Traduit les paramètres typés d'une lecture en {@link SearchRequest} du SDK : aucune route n'expose de recherche
 * générique, les noms de propriétés restent dans le BFF ({@code docs/backend/conventions.md}).
 */
public final class SearchRules {

    private SearchRules() {
    }

    public static SearchRequest of(List<FilterRequest> filters, SortRequest sort, int page, int size) {
        return new SearchRequest(filters, List.of(sort), new PageRequest(page, size));
    }

    public static FilterRequest equalTo(String property, Object value) {
        return new FilterRequest(property, FilterOperator.EQUALS, value, null, null);
    }

    public static FilterRequest in(String property, List<?> values) {
        return new FilterRequest(property, FilterOperator.IN, null, null, List.copyOf(values));
    }

    public static FilterRequest contains(String property, String value) {
        return new FilterRequest(property, FilterOperator.CONTAINS, value, null, null);
    }

    public static FilterRequest greaterThan(String property, Object value) {
        return new FilterRequest(property, FilterOperator.GREATER_THAN, value, null, null);
    }

    public static SortRequest descending(String property) {
        return new SortRequest(property, SortDirection.DESC);
    }

    public static SortRequest ascending(String property) {
        return new SortRequest(property, SortDirection.ASC);
    }
}
