package com.joutio.bff.moderation.infrastructure.in.declaration.request;

import com.joutio.bff.catalog.domain.model.ModerationNoteRules;
import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Corps de {@code reinstate-user} : une levée manuelle de la suspension, avec une note facultative. */
public record ReinstateUserRequest(@NotBlank String userId,
                                   @Nullable @Size(max = ModerationNote.MAX_LENGTH) String note) {

    public UserCommand.ReinstateUserCommand toCommand(SessionPlayer admin) {
        return new UserCommand.ReinstateUserCommand(
                new UserIdentifier(userId),
                SuspensionReinstatementReason.MANUAL,
                ModerationNoteRules.accountNote(note),
                admin.userId(),
                Instant.now());
    }
}
