package com.joutio.bff.notice.application.aggregate;

import com.joutio.bff.notice.domain.command.DecideContentNoticeCommand;
import com.joutio.bff.notice.domain.model.ContentNoticeOutcome;
import com.joutio.bff.notice.domain.model.ContentNoticeSnapshot;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.domain.model.Notifier;
import com.joutio.bff.notice.domain.model.NotifierQuality;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static com.joutio.bff.notice.domain.ContentNoticeFixtures.submission;
import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContentNoticeAggregateTest {

    private static final Instant RECEIVED_AT = Instant.parse("2026-11-15T10:00:00Z");

    @Test
    void a_received_notice_awaits_a_decision() {
        ContentNoticeSnapshot notice = ContentNoticeAggregate.receive(submission(true, false, "1.2.3.4"), RECEIVED_AT)
                .snapshot();

        assertThat(notice.status()).isEqualTo(ContentNoticeStatus.RECEIVED);
        assertThat(notice.receivedAt()).isEqualTo(RECEIVED_AT);
        assertThat(notice.decision()).isNull();
    }

    @Test
    void a_notice_requires_good_faith() {
        assertThatThrownBy(() -> ContentNoticeAggregate.receive(submission(false, false, "1.2.3.4"), RECEIVED_AT))
                .is(problem(BffError.CONTENT_NOTICE_GOOD_FAITH_REQUIRED));
    }

    @Test
    void a_decision_sets_the_status_from_its_outcome() {
        ContentNoticeAggregate notice = ContentNoticeAggregate.receive(submission(true, false, "1.2.3.4"), RECEIVED_AT);
        UserIdentifier admin = new UserIdentifier("admin");

        notice.decide(new DecideContentNoticeCommand(notice.getId(),
                        ContentNoticeOutcome.TOPIC_CLOSED,
                        " Image reproduite ",
                        admin),
                RECEIVED_AT.plusSeconds(60));

        ContentNoticeSnapshot actioned = notice.snapshot();
        assertThat(actioned.status()).isEqualTo(ContentNoticeStatus.ACTIONED);
        assertThat(actioned.decision().reason()).isEqualTo("Image reproduite");
        assertThat(actioned.decision().decidedBy()).isEqualTo(admin);

        ContentNoticeAggregate reloaded = ContentNoticeAggregate.from(actioned);
        reloaded.decide(new DecideContentNoticeCommand(notice.getId(),
                        ContentNoticeOutcome.REJECTED,
                        "Pas de droit établi",
                        admin),
                RECEIVED_AT.plusSeconds(120));

        assertThat(reloaded.snapshot().status()).isEqualTo(ContentNoticeStatus.REJECTED);
    }

    @Test
    void a_notifier_needs_a_name() {
        assertThatThrownBy(() -> new Notifier(" ", "ana@example.test", NotifierQuality.THIRD_PARTY))
                .is(problem(BffError.INVALID_CONTENT_NOTICE));
    }
}
