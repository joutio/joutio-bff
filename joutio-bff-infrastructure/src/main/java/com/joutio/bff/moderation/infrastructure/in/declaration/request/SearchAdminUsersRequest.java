package com.joutio.bff.moderation.infrastructure.in.declaration.request;

import com.joutio.bff.moderation.domain.model.SearchAdminUsersQuery;
import com.joutio.identity.domain.model.AccountStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Paramètres de {@code admin-users}, le catalogue des comptes : {@code q} est un fragment d'e-mail (avec {@code @}) ou
 * un id exact ; {@code userIds} restreint aux comptes trouvés par pseudonyme ({@code admin-player-suggestions}),
 * vide = aucun.
 */
public record SearchAdminUsersRequest(@Nullable String q,
                                      @Nullable List<String> userIds,
                                      @Nullable AccountStatus status,
                                      @Nullable Boolean reportedOnly,
                                      @Nullable @Min(0) Integer page,
                                      @Nullable @Min(1) @Max(100) Integer size) {

    public SearchAdminUsersQuery toQuery() {
        return SearchAdminUsersQuery.of(
                q,
                userIds,
                status,
                reportedOnly,
                page,
                size);
    }
}
