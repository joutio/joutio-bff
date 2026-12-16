package com.joutio.bff.moderation.infrastructure.in.api.request;

import com.joutio.bff.notice.domain.command.DecideContentNoticeCommand;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ContentNoticeOutcome;
import com.joutio.identity.domain.identifier.UserIdentifier;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Décision motivée d'une notification ({@code POST /api/admin/content-notices/{id}/decision}). */
public record DecideContentNoticeRequest(
        @NotNull ContentNoticeOutcome decision,
        @NotBlank @Size(max = 1000) String reason) {

    public DecideContentNoticeCommand toCommand(ContentNoticeIdentifier noticeId, UserIdentifier admin) {
        return new DecideContentNoticeCommand(noticeId, decision, reason, admin);
    }
}
