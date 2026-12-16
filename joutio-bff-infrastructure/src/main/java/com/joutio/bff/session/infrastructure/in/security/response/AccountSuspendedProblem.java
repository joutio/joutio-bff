package com.joutio.bff.session.infrastructure.in.security.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.joutio.identity.domain.query.UserAccount;
import org.jspecify.annotations.Nullable;

/**
 * Corps de la {@code 403 urn:joutio:authorization:accountSuspended}. {@code suspendedUntil} (ISO-8601) : absent pour
 * une suspension sans échéance ; {@code suspensionReason} (nom du motif) : absent sans suspension connue.
 */
public record AccountSuspendedProblem(String type,
                                      String title,
                                      int status,
                                      String detail,
                                      String instance,
                                      @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable String suspendedUntil,
                                      @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable String suspensionReason) {

    public static AccountSuspendedProblem of(String instance, UserAccount.@Nullable Suspension suspension) {
        String suspendedUntil = null;
        String suspensionReason = null;
        if (suspension != null) {
            if (suspension.suspendedUntil() != null) {
                suspendedUntil = suspension.suspendedUntil().toString();
            }
            suspensionReason = suspension.reason().name();
        }
        return new AccountSuspendedProblem(
                "urn:joutio:authorization:accountSuspended",
                "Compte suspendu",
                403,
                "Ce compte est suspendu. Consulte l'email reçu pour connaître le motif et l'échéance.",
                instance,
                suspendedUntil,
                suspensionReason);
    }
}
