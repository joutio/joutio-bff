package com.joutio.bff.moderation.infrastructure.in.declaration.request;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.UserQuery;
import jakarta.validation.constraints.NotBlank;

/** Paramètres de {@code admin-user} : le dossier d'un compte. */
public record GetAdminUserDetailRequest(@NotBlank String userId) {

    public UserQuery.GetAdminUserDetailQuery toQuery() {
        return new UserQuery.GetAdminUserDetailQuery(new UserIdentifier(userId));
    }
}
