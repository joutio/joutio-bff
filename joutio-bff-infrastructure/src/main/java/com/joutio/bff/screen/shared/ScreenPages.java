package com.joutio.bff.screen.shared;

import com.joutio.microservice.core.infrastructure.in.api.request.PageRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** La page demandée d'une liste d'écran, lue chez son service : la première, de 20 éléments, sans précision. */
public final class ScreenPages {

    public static final int DEFAULT_SIZE = 20;

    private ScreenPages() {
    }

    public static PageRequest of(@Nullable Integer page, @Nullable Integer size) {
        int number = 0;
        if (page != null) {
            number = page;
        }
        int length = DEFAULT_SIZE;
        if (size != null) {
            length = size;
        }
        return new PageRequest(number, length);
    }

    /** La page lue chez le service, avec ses éléments tels que l'écran les montre, dans le même ordre. */
    public static <T> SearchResponse<T> withContent(SearchResponse<?> page, List<T> content) {
        return new SearchResponse<>(content, page.pageNumber(), page.pageSize(), page.totalElements(),
                page.totalPages(), page.sorts(), page.first(), page.last(), page.empty());
    }

    /** Une page vide, quand il n'y a rien à lire chez le service. */
    public static <T> SearchResponse<T> empty(PageRequest page) {
        return new SearchResponse<>(List.of(), page.number(), page.size(), 0, 0, List.of(), true, true, true);
    }
}
