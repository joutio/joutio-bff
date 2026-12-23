package com.joutio.bff.admin.user;

import com.joutio.identity.domain.model.AccountStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Paramètres de {@code GET /api/admin/users} : {@code q} est un fragment d'e-mail (avec {@code @}), un id exact ou un
 * pseudonyme ; les plus récents d'abord, 20 par page.
 */
public record AdminUsersScreenRequest(@Nullable @Size(max = 100) String q,
                                @Nullable AccountStatus status,
                                @Nullable Boolean reportedOnly,
                                @Nullable @Min(0) Integer page,
                                @Nullable @Min(1) @Max(100) Integer size) {
}
