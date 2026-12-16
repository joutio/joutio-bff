package com.joutio.bff.moderation.infrastructure.in.declaration.request;

import com.joutio.bff.catalog.domain.model.ModerationNoteRules;
import com.joutio.identity.domain.command.UserReportCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.UserReportResolution;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Corps de {@code resolve-user-report} : un signalement, par son fil ({@code threadId} lu dans le dossier). */
public record ResolveUserReportRequest(
        @NotBlank String threadId,
        @NotBlank String reportId,
        @NotNull UserReportResolution resolution,
        @Nullable @Size(max = ModerationNote.MAX_LENGTH) String note) {

    public UserReportCommand.ResolveUserReportCommand toCommand(String adminId) {
        return new UserReportCommand.ResolveUserReportCommand(
                new UserReportThreadIdentifier(threadId),
                new UserReportIdentifier(reportId),
                resolution,
                new UserIdentifier(adminId),
                ModerationNoteRules.accountNote(note),
                Instant.now());
    }
}
