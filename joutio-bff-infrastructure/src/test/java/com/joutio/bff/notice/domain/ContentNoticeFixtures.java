package com.joutio.bff.notice.domain;

import com.joutio.bff.notice.domain.command.ContentNoticeCommand.DecideContentNoticeCommand;
import com.joutio.bff.notice.domain.command.ContentNoticeCommand.SubmitContentNoticeCommand;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ClientAddress;
import com.joutio.bff.notice.domain.model.ContentNoticeCategory;
import com.joutio.bff.notice.domain.model.ContentNoticeClaim;
import com.joutio.bff.notice.domain.model.ContentNoticeOutcome;
import com.joutio.bff.notice.domain.model.NoticedContent;
import com.joutio.bff.notice.domain.model.Notifier;
import com.joutio.bff.notice.domain.model.NotifierQuality;
import com.joutio.identity.domain.identifier.UserIdentifier;

import java.time.Instant;

/** Notifications de test. */
public final class ContentNoticeFixtures {

    public static final Instant RECEIVED_AT = Instant.parse("2026-11-15T10:00:00Z");
    public static final UserIdentifier ADMIN = new UserIdentifier("admin");

    private ContentNoticeFixtures() {
    }

    public static SubmitContentNoticeCommand submission(boolean goodFaith, boolean trapFilled, String address) {
        return new SubmitContentNoticeCommand(
                ContentNoticeIdentifier.random(),
                new Notifier("Ana Martin", "ana@example.test", NotifierQuality.RIGHTS_HOLDER),
                new NoticedContent("https://go.joutio.com/t/topic-1", ContentNoticeCategory.COPYRIGHT),
                new ContentNoticeClaim("La vignette du sujet reproduit ma photographie sans autorisation.",
                        "Photo publiée sur mon site"),
                goodFaith,
                trapFilled,
                null,
                new ClientAddress(address),
                RECEIVED_AT);
    }

    public static DecideContentNoticeCommand decision(ContentNoticeIdentifier noticeId,
                                                      ContentNoticeOutcome outcome,
                                                      String reason,
                                                      Instant decidedAt) {
        return new DecideContentNoticeCommand(noticeId, outcome, reason, ADMIN, decidedAt);
    }
}
