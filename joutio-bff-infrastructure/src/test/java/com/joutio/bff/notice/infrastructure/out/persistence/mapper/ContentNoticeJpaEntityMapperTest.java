package com.joutio.bff.notice.infrastructure.out.persistence.mapper;

import com.joutio.bff.notice.application.aggregate.ContentNotice;
import com.joutio.bff.notice.domain.model.ContentNoticeOutcome;
import com.joutio.bff.notice.infrastructure.out.persistence.entity.ContentNoticeJpaEntity;
import org.junit.jupiter.api.Test;

import static com.joutio.bff.notice.domain.ContentNoticeFixtures.RECEIVED_AT;
import static com.joutio.bff.notice.domain.ContentNoticeFixtures.decision;
import static com.joutio.bff.notice.domain.ContentNoticeFixtures.submission;
import static org.assertj.core.api.Assertions.assertThat;

class ContentNoticeJpaEntityMapperTest {

    @Test
    void a_notice_survives_the_round_trip_through_its_entity() {
        ContentNotice notice = ContentNotice.receive(submission(true, false, "1.2.3.4"));
        notice.handle(decision(notice.getId(), ContentNoticeOutcome.IMAGE_REMOVED, "Image retirée",
                RECEIVED_AT.plusSeconds(60)));

        ContentNoticeJpaEntity entity = ContentNoticeJpaEntityMapper.toEntity(notice);
        assertThat(entity.getVersion()).isNull();
        entity.setVersion(2L);
        ContentNotice restored = ContentNoticeJpaEntityMapper.toAggregate(entity);

        assertThat(restored.version()).contains(2L);
        assertThat(restored.pendingEvents()).isEmpty();
        assertThat(restored).usingRecursiveComparison().ignoringFields("version", "pendingEvents").isEqualTo(notice);
    }
}
