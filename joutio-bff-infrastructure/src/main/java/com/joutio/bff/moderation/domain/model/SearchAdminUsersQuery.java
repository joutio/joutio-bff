package com.joutio.bff.moderation.domain.model;

import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Le catalogue des comptes demandé par la console ({@code admin-users}), les plus récents d'abord, 20 par page :
 * {@code text} est un fragment d'e-mail (avec {@code @}) ou un id exact ; {@code userIds} restreint aux comptes trouvés
 * par pseudonyme, une liste vide ne désignant aucun compte.
 */
public record SearchAdminUsersQuery(@Nullable String text,
                                    @Nullable List<String> userIds,
                                    @Nullable AccountStatus status,
                                    boolean reportedOnly,
                                    int page,
                                    int size) implements ValueObject {

    private static final int DEFAULT_SIZE = 20;

    /** La recherche demandée ; les paramètres absents prennent leur valeur par défaut. */
    public static SearchAdminUsersQuery of(@Nullable String text,
                                           @Nullable List<String> userIds,
                                           @Nullable AccountStatus status,
                                           @Nullable Boolean reportedOnly,
                                           @Nullable Integer page,
                                           @Nullable Integer size) {
        return new SearchAdminUsersQuery(
                text,
                userIds,
                status,
                Boolean.TRUE.equals(reportedOnly),
                Objects.requireNonNullElse(page, 0),
                Objects.requireNonNullElse(size, DEFAULT_SIZE));
    }

    /** Une liste d'ids vide ne désigne aucun compte : la page est vide sans rien demander. */
    public boolean selectsNoUser() {
        return userIds != null && userIds.isEmpty();
    }

    /** La recherche relayée à identity. */
    public UserQuery.GetAdminUserPageQuery toAdminUserPageQuery() {
        List<FilterRequest> filters = new ArrayList<>();
        if (text != null && !text.isBlank()) {
            String trimmed = text.trim();
            if (trimmed.contains("@")) {
                filters.add(SearchRules.contains("email", trimmed.toLowerCase(Locale.ROOT)));
            } else {
                filters.add(SearchRules.equalTo("userId", trimmed));
            }
        }
        if (userIds != null) {
            filters.add(SearchRules.in("userId", userIds));
        }
        if (status != null) {
            filters.add(SearchRules.equalTo("status", status.name()));
        }
        if (reportedOnly) {
            filters.add(SearchRules.greaterThan("totalReports", 0));
        }
        SearchRequest request = SearchRules.of(
                filters,
                SearchRules.descending("createdAt"),
                page,
                size);
        return new UserQuery.GetAdminUserPageQuery(request);
    }
}
