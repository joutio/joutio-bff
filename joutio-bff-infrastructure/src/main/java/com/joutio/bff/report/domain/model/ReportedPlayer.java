package com.joutio.bff.report.domain.model;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.UserReportSnapshot;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * Le joueur signalé : le statut de son compte (identity) et l'instantané de son profil public (player), {@code null}
 * pour un profil absent ou illisible.
 */
public record ReportedPlayer(UserIdentifier targetId,
                             AccountStatus status,
                             @Nullable UserReportSnapshot profile) implements ValueObject {

    public boolean deleted() {
        return status == AccountStatus.DELETED;
    }
}
