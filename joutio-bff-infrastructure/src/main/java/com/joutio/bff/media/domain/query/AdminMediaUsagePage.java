package com.joutio.bff.media.domain.query;

import org.jmolecules.architecture.cqrs.QueryModel;

import java.util.List;

/** Une page de l'usage par joueur, à la pagination de la surface web ({@code ?page=&size=}). */
@QueryModel
public record AdminMediaUsagePage(
        List<AdminMediaUsage> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last) {

    public static AdminMediaUsagePage of(List<AdminMediaUsage> content, int page, int size, long totalElements) {
        int totalPages = (int) ((totalElements + size - 1) / size);
        boolean first = page == 0;
        boolean last = page >= totalPages - 1;
        return new AdminMediaUsagePage(content, page, size, totalElements, totalPages, first, last);
    }
}
