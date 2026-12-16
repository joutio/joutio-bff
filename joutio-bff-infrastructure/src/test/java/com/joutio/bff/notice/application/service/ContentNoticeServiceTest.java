package com.joutio.bff.notice.application.service;

import com.joutio.bff.notice.domain.command.DecideContentNoticeCommand;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ContentNoticeOutcome;
import com.joutio.bff.notice.domain.model.ContentNoticeRules;
import com.joutio.bff.notice.domain.model.ContentNoticeSnapshot;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.domain.port.out.ContentNoticeRepositoryPort;
import com.joutio.bff.notice.domain.query.ContentNotice;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.joutio.bff.notice.domain.ContentNoticeFixtures.submission;
import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContentNoticeServiceTest {

    private final List<ContentNoticeSnapshot> saved = new ArrayList<>();
    private final ContentNoticeRepositoryPort repository = new ContentNoticeRepositoryPort() {
        @Override
        public void save(ContentNoticeSnapshot notice) {
            saved.removeIf(existing -> existing.id().equals(notice.id()));
            saved.add(notice);
        }

        @Override
        public Optional<ContentNoticeSnapshot> findById(ContentNoticeIdentifier id) {
            return saved.stream().filter(notice -> notice.id().equals(id)).findFirst();
        }

        @Override
        public List<ContentNoticeSnapshot> findByStatus(@Nullable ContentNoticeStatus status, int page, int size) {
            return saved.stream().filter(notice -> status == null || notice.status() == status).toList();
        }

        @Override
        public long countByStatus(ContentNoticeStatus status) {
            return saved.stream().filter(notice -> notice.status() == status).count();
        }
    };
    private final ContentNoticeService service =
            new ContentNoticeService(repository, Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneOffset.UTC));

    @Test
    void submit_records_the_notice_as_received() {
        ContentNoticeIdentifier id = service.submit(submission(true, false, "1.2.3.4"));

        assertThat(saved).singleElement().satisfies(notice -> {
            assertThat(notice.id()).isEqualTo(id);
            assertThat(notice.status()).isEqualTo(ContentNoticeStatus.RECEIVED);
        });
        assertThat(service.summary().received()).isEqualTo(1);
    }

    @Test
    void submit_requires_good_faith_and_ignores_robots() {
        assertThatThrownBy(() -> service.submit(submission(false, false, "1.2.3.4")))
                .is(problem(BffError.CONTENT_NOTICE_GOOD_FAITH_REQUIRED));

        service.submit(submission(true, true, "1.2.3.4"));
        assertThat(saved).isEmpty();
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
    void decide_records_the_motivated_decision() {
        ContentNoticeIdentifier id = service.submit(submission(true, false, "1.2.3.4"));

        ContentNotice decided = service.decide(new DecideContentNoticeCommand(id,
                ContentNoticeOutcome.TOPIC_CLOSED,
                "Image reproduite sans droit",
                new UserIdentifier("admin")));

        assertThat(decided.status()).isEqualTo(ContentNoticeStatus.ACTIONED);
        assertThat(decided.decisionReason()).isEqualTo("Image reproduite sans droit");
        assertThat(decided.decidedBy()).isEqualTo("admin");
        assertThat(service.search(ContentNoticeStatus.ACTIONED, 0, 20)).hasSize(1);
        assertThat(service.summary().received()).isZero();
    }

    @Test
    void decide_refuses_an_unknown_notice() {
        DecideContentNoticeCommand command = new DecideContentNoticeCommand(new ContentNoticeIdentifier(UUID.randomUUID()),
                ContentNoticeOutcome.REJECTED,
                "Inconnue",
                new UserIdentifier("admin"));

        assertThatThrownBy(() -> service.decide(command)).is(problem(BffError.CONTENT_NOTICE_NOT_FOUND));
    }
}
