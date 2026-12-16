package com.joutio.bff.moderation.domain.model;

import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * La file des joueurs signalés demandée par la console ({@code admin-user-reports}), groupée par joueur : les
 * signalements ouverts et le dernier signalement d'abord par défaut, 20 par page.
 */
public record SearchUserReportsQuery(UserReportQueue queue,
                                     boolean suspendedOnly,
                                     UserReportSort sort,
                                     int page,
                                     int size) implements ValueObject {

    private static final int DEFAULT_SIZE = 20;

    public SearchUserReportsQuery {
        Objects.requireNonNull(queue);
        Objects.requireNonNull(sort);
    }

    /** La file demandée ; les paramètres absents prennent leur valeur par défaut. */
    public static SearchUserReportsQuery of(@Nullable UserReportQueue queue,
                                            @Nullable Boolean suspendedOnly,
                                            @Nullable UserReportSort sort,
                                            @Nullable Integer page,
                                            @Nullable Integer size) {
        return new SearchUserReportsQuery(
                Objects.requireNonNullElse(queue, UserReportQueue.OPEN),
                Boolean.TRUE.equals(suspendedOnly),
                Objects.requireNonNullElse(sort, UserReportSort.RECENT_REPORT),
                Objects.requireNonNullElse(page, 0),
                Objects.requireNonNullElse(size, DEFAULT_SIZE));
    }

    /** La recherche relayée à identity. */
    public UserQuery.GetAdminUserPageQuery toAdminUserPageQuery() {
        String counted = "totalReports";
        if (queue == UserReportQueue.OPEN) {
            counted = "openReports";
        }
        List<FilterRequest> filters = new ArrayList<>();
        filters.add(SearchRules.greaterThan(counted, 0));
        if (suspendedOnly) {
            filters.add(SearchRules.equalTo("status", AccountStatus.SUSPENDED.name()));
        }
        SortRequest order = SearchRules.descending("lastReportedAt");
        if (sort == UserReportSort.MOST_REPORTS) {
            order = SearchRules.descending("openReports");
        }
        return new UserQuery.GetAdminUserPageQuery(SearchRules.of(filters, order, page, size));
    }
}
