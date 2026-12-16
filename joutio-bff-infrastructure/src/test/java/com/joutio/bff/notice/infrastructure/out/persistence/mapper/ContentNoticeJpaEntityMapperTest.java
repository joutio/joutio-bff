package com.joutio.bff.notice.infrastructure.out.persistence.mapper;

import com.joutio.bff.notice.application.aggregate.ContentNoticeAggregate;
import com.joutio.bff.notice.domain.command.DecideContentNoticeCommand;
import com.joutio.bff.notice.domain.model.ContentNoticeOutcome;
import com.joutio.bff.notice.domain.model.ContentNoticeSnapshot;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static com.joutio.bff.notice.domain.ContentNoticeFixtures.submission;
import static org.assertj.core.api.Assertions.assertThat;

class ContentNoticeJpaEntityMapperTest {

    @Test
    void a_notice_survives_the_round_trip_through_its_entity() {
        Instant receivedAt = Instant.parse("2026-11-15T10:00:00Z");
        ContentNoticeAggregate notice = ContentNoticeAggregate.receive(submission(true, false, "1.2.3.4"), receivedAt);
        notice.decide(new DecideContentNoticeCommand(notice.getId(),
                        ContentNoticeOutcome.IMAGE_REMOVED,
                        "Image retirée",
                        new UserIdentifier("admin")),
                receivedAt.plusSeconds(60));
        ContentNoticeSnapshot decided = notice.snapshot();

        ContentNoticeSnapshot restored = ContentNoticeJpaEntityMapper.toSnapshot(ContentNoticeJpaEntityMapper.toEntity(decided));

        assertThat(restored).isEqualTo(decided);
    }
}
