package com.joutio.bff.notice.application.service;

import com.joutio.bff.notice.application.aggregate.ContentNotice;
import com.joutio.bff.notice.application.port.out.ContentNotices;
import com.joutio.bff.notice.domain.event.ContentNoticeEvent.ContentNoticeDecidedEvent;
import com.joutio.bff.notice.domain.event.ContentNoticeEvent.ContentNoticeReceivedEvent;
import com.joutio.bff.notice.domain.event.ContentNoticeEvent;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ContentNoticeOutcome;
import com.joutio.bff.notice.domain.model.ContentNoticeRules;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.domain.model.ReadContentNoticeQuery;
import com.joutio.bff.notice.domain.model.SearchContentNoticesQuery;
import com.joutio.bff.notice.domain.query.ContentNoticeEntry;
import com.joutio.bff.shared.domain.exception.BffError;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.joutio.bff.notice.domain.ContentNoticeFixtures.RECEIVED_AT;
import static com.joutio.bff.notice.domain.ContentNoticeFixtures.decision;
import static com.joutio.bff.notice.domain.ContentNoticeFixtures.submission;
import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** La réception publique (robots écartés, débit limité), la décision par la boucle commune et la file de la console. */
class ContentNoticeServiceTest {

    private final List<ContentNotice> saved = new ArrayList<>();
    private final List<ContentNoticeEvent> published = new ArrayList<>();
    private final ContentNotices notices = new ContentNotices() {
        @Override
        public void save(ContentNotice notice) {
            saved.removeIf(existing -> existing.getId().equals(notice.getId()));
            saved.add(notice);
        }

        @Override
        public Optional<ContentNotice> findById(ContentNoticeIdentifier id) {
            return saved.stream().filter(notice -> notice.getId().equals(id)).findFirst();
        }

        @Override
        public List<ContentNotice> search(SearchContentNoticesQuery query) {
            return saved.stream().filter(notice -> query.status() == null || notice.status() == query.status()).toList();
        }

        @Override
        public long countByStatus(ContentNoticeStatus status) {
            return saved.stream().filter(notice -> notice.status() == status).count();
        }
    };
    private final ContentNoticeService service = new ContentNoticeService(notices, published::add);

    @Test
    void submit_records_the_notice_as_received_and_publishes_it() {
        ContentNoticeIdentifier id = service.submit(submission(true, false, "1.2.3.4"));

        assertThat(saved).singleElement().satisfies(notice -> {
            assertThat(notice.getId()).isEqualTo(id);
            assertThat(notice.status()).isEqualTo(ContentNoticeStatus.RECEIVED);
        });
        assertThat(published).singleElement().isInstanceOf(ContentNoticeReceivedEvent.class);
        assertThat(service.summary().received()).isEqualTo(1);
    }

    @Test
    void submit_requires_good_faith_and_ignores_robots() {
        assertThatThrownBy(() -> service.submit(submission(false, false, "1.2.3.4")))
                .is(problem(BffError.CONTENT_NOTICE_GOOD_FAITH_REQUIRED));

        service.submit(submission(true, true, "1.2.3.4"));
        assertThat(saved).isEmpty();
        assertThat(published).isEmpty();
    }

    @Test
    void submit_limits_notices_per_address_and_window() {
        for (int i = 0; i < ContentNoticeRules.MAX_PER_WINDOW; i++) {
            service.submit(submission(true, false, "1.2.3.4"));
        }

        assertThatThrownBy(() -> service.submit(submission(true, false, "1.2.3.4")))
                .is(problem(BffError.CONTENT_NOTICE_TOO_MANY));
        service.submit(submission(true, false, "5.6.7.8"));
        assertThat(saved).hasSize(ContentNoticeRules.MAX_PER_WINDOW + 1);
    }

    @Test
    void decide_records_the_motivated_decision_and_returns_the_notice() {
        ContentNoticeIdentifier id = service.submit(submission(true, false, "1.2.3.4"));

        ContentNoticeIdentifier decidedId = service.decide(decision(id, ContentNoticeOutcome.TOPIC_CLOSED,
                "Image reproduite sans droit", RECEIVED_AT.plusSeconds(60)));

        assertThat(decidedId).isEqualTo(id);
        ContentNoticeEntry decided = service.read(new ReadContentNoticeQuery(id));
        assertThat(decided.status()).isEqualTo(ContentNoticeStatus.ACTIONED);
        assertThat(decided.decisionReason()).isEqualTo("Image reproduite sans droit");
        assertThat(decided.decidedBy()).isEqualTo("admin");
        assertThat(published).last().isInstanceOf(ContentNoticeDecidedEvent.class);
        assertThat(service.search(SearchContentNoticesQuery.of(ContentNoticeStatus.ACTIONED, 0, 20))).hasSize(1);
        assertThat(service.summary().received()).isZero();
    }

    @Test
    void decide_and_read_refuse_an_unknown_notice() {
        ContentNoticeIdentifier unknown = ContentNoticeIdentifier.random();

        assertThatThrownBy(() -> service.decide(decision(unknown, ContentNoticeOutcome.REJECTED, "Inconnue",
                RECEIVED_AT))).is(problem(BffError.CONTENT_NOTICE_NOT_FOUND));
        assertThatThrownBy(() -> service.read(new ReadContentNoticeQuery(unknown))).is(problem(BffError.CONTENT_NOTICE_NOT_FOUND));
    }

    @Test
    void a_page_of_the_queue_is_bounded() {
        assertThat(SearchContentNoticesQuery.of(null, -3, 1000))
                .isEqualTo(new SearchContentNoticesQuery(null, 0, ContentNoticeRules.MAX_PAGE_SIZE));
    }
}
