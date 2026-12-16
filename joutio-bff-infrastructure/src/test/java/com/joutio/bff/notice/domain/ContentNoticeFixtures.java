package com.joutio.bff.notice.domain;

import com.joutio.bff.notice.domain.command.SubmitContentNoticeCommand;
import com.joutio.bff.notice.domain.model.ClientAddress;
import com.joutio.bff.notice.domain.model.ContentNoticeCategory;
import com.joutio.bff.notice.domain.model.ContentNoticeClaim;
import com.joutio.bff.notice.domain.model.NoticedContent;
import com.joutio.bff.notice.domain.model.Notifier;
import com.joutio.bff.notice.domain.model.NotifierQuality;

/** Notifications de test. */
public final class ContentNoticeFixtures {

    private ContentNoticeFixtures() {
    }

    public static SubmitContentNoticeCommand submission(boolean goodFaith, boolean trapFilled, String address) {
        return new SubmitContentNoticeCommand(
                new Notifier("Ana Martin", "ana@example.test", NotifierQuality.RIGHTS_HOLDER),
                new NoticedContent("https://go.joutio.com/t/topic-1", ContentNoticeCategory.COPYRIGHT),
                new ContentNoticeClaim("La vignette du sujet reproduit ma photographie sans autorisation.",
                        "Photo publiée sur mon site"),
                goodFaith,
                trapFilled,
                null,
                new ClientAddress(address));
    }
}
