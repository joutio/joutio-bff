package com.joutio.bff.domain.query;

import org.jmolecules.architecture.cqrs.QueryModel;
import java.util.List;

/**
 * Enveloppe de pagination de la surface web : {@code ?page=&size=} en entrée.
 */
@QueryModel
public record AdminPage<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {

    public static <T> AdminPage<T> of(List<T> content, int page, int size, long totalElements) {
        int totalPages = size <= 0 ? 0 : (int) ((totalElements + size - 1) / size);
        return new AdminPage<>(content, page, size, totalElements, totalPages,
                page == 0, page >= totalPages - 1);
    }
}
