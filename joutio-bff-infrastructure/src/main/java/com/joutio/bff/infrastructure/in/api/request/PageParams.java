package com.joutio.bff.infrastructure.in.api.request;

import com.joutio.bff.application.problem.BffError;

/**
 * Validation des paramètres de pagination de la surface web.
 */
public final class PageParams {

    private PageParams() {
    }

    public static void validate(int page, int size, int maxSize) {
        if (page < 0) {
            throw BffError.INVALID_REQUEST_PARAMETER.problem("page must be greater than or equal to 0")
                    .with("parameter", "page");
        }
        if (size < 1 || size > maxSize) {
            throw BffError.INVALID_REQUEST_PARAMETER.problem("size must be between 1 and " + maxSize)
                    .with("parameter", "size");
        }
    }
}
