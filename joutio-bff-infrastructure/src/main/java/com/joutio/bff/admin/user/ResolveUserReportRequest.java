package com.joutio.bff.admin.user;

import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.identity.domain.command.UserReportCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.UserReportResolution;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Corps de {@code PUT /api/admin/user-report-threads/{threadId}/reports/{reportId}/resolution} : la décision sur un
 * signalement, sans effet s'il est déjà tranché.
 */
public record ResolveUserReportRequest(@NotNull UserReportResolution resolution,
                                       @Nullable @Size(max = ModerationNote.MAX_LENGTH) String note) {

    public UserReportCommand.ResolveUserReportCommand toCommand(UserReportThreadIdentifier threadId,
                                                                UserReportIdentifier reportId,
                                                                UserIdentifier adminId) {
        return new UserReportCommand.ResolveUserReportCommand(
                threadId,
                reportId,
                resolution,
                adminId,
                OptionalTextRules.of(note, ModerationNote::new));
    }
}
