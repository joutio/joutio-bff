package com.joutio.bff.admin.user;

import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** Corps de {@code PUT /api/admin/users/{userId}/reinstatement} : la levée manuelle d'une suspension, avec une note. */
public record ReinstateUserRequest(@Nullable @Size(max = ModerationNote.MAX_LENGTH) String note) {

    public UserCommand.ReinstateUserCommand toCommand(UserIdentifier userId, UserIdentifier adminId) {
        return new UserCommand.ReinstateUserCommand(
                userId,
                SuspensionReinstatementReason.MANUAL,
                OptionalTextRules.of(note, ModerationNote::new),
                adminId);
    }
}
