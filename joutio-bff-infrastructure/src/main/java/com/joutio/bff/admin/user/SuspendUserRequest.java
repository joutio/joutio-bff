package com.joutio.bff.admin.user;

import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.ModerationTerm;
import com.joutio.identity.domain.model.UserSuspensionReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Corps de {@code PUT /api/admin/users/{userId}/suspension} : le motif, une note interne et la durée en heures, absente
 * pour une suspension définitive. Identity date la suspension et en juge la durée.
 */
public record SuspendUserRequest(@NotNull UserSuspensionReason reason,
                                 @Nullable @Size(max = ModerationNote.MAX_LENGTH) String note,
                                 @Nullable @Positive Integer durationHours) {

    public UserCommand.SuspendUserCommand toCommand(UserIdentifier userId, UserSuspensionIdentifier suspensionId,
                                                    UserIdentifier adminId) {
        return new UserCommand.SuspendUserCommand(
                userId,
                suspensionId,
                reason,
                OptionalTextRules.of(note, ModerationNote::new),
                adminId,
                ModerationTerm.ofHours(durationHours));
    }
}
