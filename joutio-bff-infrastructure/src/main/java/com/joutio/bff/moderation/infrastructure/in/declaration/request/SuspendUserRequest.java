package com.joutio.bff.moderation.infrastructure.in.declaration.request;

import com.joutio.bff.catalog.domain.model.ModerationNoteRules;
import com.joutio.bff.moderation.domain.model.SuspensionTerm;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.UserSuspensionReason;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

/**
 * Corps de {@code suspend-user} : {@code durationHours}, durée d'une suspension temporaire ; absente pour une
 * suspension définitive.
 */
public record SuspendUserRequest(
        @NotBlank String userId,
        @NotNull UserSuspensionReason reason,
        @Nullable @Size(max = ModerationNote.MAX_LENGTH) String note,
        @Nullable Integer durationHours,
        boolean permanent) {

    /** Une durée incohérente est refusée par {@link SuspensionTerm}. */
    public UserCommand.SuspendUserCommand toCommand(SessionPlayer admin) {
        Instant now = Instant.now();
        SuspensionTerm term = new SuspensionTerm(permanent, durationHours);
        return new UserCommand.SuspendUserCommand(
                new UserIdentifier(userId),
                new UserSuspensionIdentifier(UUID.randomUUID().toString()),
                reason,
                ModerationNoteRules.accountNote(note),
                admin.userId(),
                term.endFrom(now),
                now);
    }
}
