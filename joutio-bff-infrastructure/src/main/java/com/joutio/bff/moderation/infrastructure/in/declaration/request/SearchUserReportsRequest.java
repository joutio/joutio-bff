package com.joutio.bff.moderation.infrastructure.in.declaration.request;

import com.joutio.bff.moderation.domain.model.SearchUserReportsQuery;
import com.joutio.bff.moderation.domain.model.UserReportQueue;
import com.joutio.bff.moderation.domain.model.UserReportSort;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/** Paramètres de {@code admin-user-reports} : la file des joueurs signalés, groupée par joueur. */
public record SearchUserReportsRequest(@Nullable UserReportQueue status,
                                       @Nullable Boolean suspended,
                                       @Nullable UserReportSort sort,
                                       @Nullable @Min(0) Integer page,
                                       @Nullable @Min(1) @Max(100) Integer size) {

    public SearchUserReportsQuery toQuery() {
        return SearchUserReportsQuery.of(
                status,
                suspended,
                sort,
                page,
                size);
    }
}
