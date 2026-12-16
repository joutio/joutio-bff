package com.joutio.bff.catalog.domain.model;

import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Une page de la boîte de notifications ({@code notifications}) : la plus récente d'abord, page de 20. */
public final class NotificationSearchRules {

    private static final int DEFAULT_SIZE = 20;

    private NotificationSearchRules() {
    }

    /** Toutes les notifications, ou les non-lues seulement sur demande. */
    public static SearchRequest inbox(@Nullable Boolean unread, @Nullable Integer page, @Nullable Integer size) {
        List<FilterRequest> filters = new ArrayList<>();
        if (Boolean.TRUE.equals(unread)) {
            filters.add(SearchRules.equalTo("unread", true));
        }
        return SearchRules.of(
                filters,
                SearchRules.descending("createdAt"),
                Objects.requireNonNullElse(page, 0),
                Objects.requireNonNullElse(size, DEFAULT_SIZE));
    }
}
