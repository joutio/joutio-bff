package com.joutio.bff.notice.application.aggregate;

import com.joutio.bff.notice.domain.event.ContentNoticeEvent.ContentNoticeDecidedEvent;
import com.joutio.bff.notice.domain.event.ContentNoticeEvent.ContentNoticeReceivedEvent;
import com.joutio.bff.notice.domain.model.ContentNoticeDecision;
import com.joutio.bff.notice.domain.model.ContentNoticeOutcome;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.domain.model.Notifier;
import com.joutio.bff.notice.domain.model.NotifierQuality;
import com.joutio.bff.shared.domain.exception.BffError;
import org.junit.jupiter.api.Test;

import static com.joutio.bff.notice.domain.ContentNoticeFixtures.ADMIN;
import static com.joutio.bff.notice.domain.ContentNoticeFixtures.RECEIVED_AT;
import static com.joutio.bff.notice.domain.ContentNoticeFixtures.decision;
import static com.joutio.bff.notice.domain.ContentNoticeFixtures.submission;
import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Une notification reçue par son événement de réception, décidée par un événement de décision. */
class ContentNoticeTest {

    @Test
    void a_received_notice_awaits_a_decision() {
        ContentNotice notice = ContentNotice.receive(submission(true, false, "1.2.3.4"));

        assertThat(notice.status()).isEqualTo(ContentNoticeStatus.RECEIVED);
        assertThat(notice.receivedAt()).isEqualTo(RECEIVED_AT);
        assertThat(notice.decision()).isNull();
        assertThat(notice.version()).isEmpty();
        assertThat(notice.pendingEvents()).singleElement().isInstanceOf(ContentNoticeReceivedEvent.class);
    }

    @Test
    void a_notice_requires_good_faith() {
        assertThatThrownBy(() -> ContentNotice.receive(submission(false, false, "1.2.3.4")))
                .is(problem(BffError.CONTENT_NOTICE_GOOD_FAITH_REQUIRED));
    }

    @Test
    void a_decision_sets_the_status_from_its_outcome_and_a_new_one_replaces_it() {
        ContentNotice notice = ContentNotice.receive(submission(true, false, "1.2.3.4"));

        notice.handle(decision(notice.getId(), ContentNoticeOutcome.TOPIC_CLOSED, " Image reproduite ",
                RECEIVED_AT.plusSeconds(60)));

        assertThat(notice.status()).isEqualTo(ContentNoticeStatus.ACTIONED);
        assertThat(notice.decision().reason()).isEqualTo("Image reproduite");
        assertThat(notice.decision().decidedBy()).isEqualTo(ADMIN);
        assertThat(notice.pendingEvents()).last().isEqualTo(new ContentNoticeDecidedEvent(notice.getId(),
                new ContentNoticeDecision(ContentNoticeOutcome.TOPIC_CLOSED, "Image reproduite", ADMIN,
                        RECEIVED_AT.plusSeconds(60))));

        notice.handle(decision(notice.getId(), ContentNoticeOutcome.REJECTED, "Pas de droit établi",
                RECEIVED_AT.plusSeconds(120)));

        assertThat(notice.status()).isEqualTo(ContentNoticeStatus.REJECTED);
    }

    @Test
    void a_notifier_needs_a_name() {
        assertThatThrownBy(() -> new Notifier(" ", "ana@example.test", NotifierQuality.THIRD_PARTY))
                .is(problem(BffError.INVALID_CONTENT_NOTICE));
    }
}
