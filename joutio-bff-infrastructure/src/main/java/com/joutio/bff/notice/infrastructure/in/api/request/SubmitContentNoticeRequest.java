package com.joutio.bff.notice.infrastructure.in.api.request;

import com.joutio.bff.notice.domain.command.ContentNoticeCommand.SubmitContentNoticeCommand;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ClientAddress;
import com.joutio.bff.notice.domain.model.ContentNoticeCategory;
import com.joutio.bff.notice.domain.model.ContentNoticeClaim;
import com.joutio.bff.notice.domain.model.ContentNoticeRules;
import com.joutio.bff.notice.domain.model.NoticedContent;
import com.joutio.bff.notice.domain.model.Notifier;
import com.joutio.bff.notice.domain.model.NotifierQuality;
import com.joutio.identity.domain.identifier.UserIdentifier;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Corps de {@code POST /api/public/content-notices} : mentions de la notification (LCEN art. 6-I-5, DSA art. 16).
 * {@code website} est un champ piège, invisible pour un humain.
 */
public record SubmitContentNoticeRequest(
        @NotBlank @Size(max = 160) String name,
        @NotBlank @Email @Size(max = 254) String email,
        @NotNull NotifierQuality quality,
        @NotBlank @Size(max = 1024) String contentUrl,
        @NotNull ContentNoticeCategory category,
        @NotBlank @Size(min = 20, max = 4000) String description,
        @Size(max = 2000) @Nullable String rightsEvidence,
        boolean goodFaith,
        @Size(max = 200) @Nullable String website) {

    public SubmitContentNoticeCommand toCommand(ContentNoticeIdentifier noticeId,
                                                @Nullable UserIdentifier reporter,
                                                ClientAddress clientAddress,
                                                Instant receivedAt) {
        return new SubmitContentNoticeCommand(
                noticeId,
                new Notifier(name, email, quality),
                new NoticedContent(contentUrl, category),
                new ContentNoticeClaim(description, rightsEvidence),
                goodFaith,
                ContentNoticeRules.trapFilled(website),
                reporter,
                clientAddress,
                receivedAt);
    }
}
