package com.joutio.bff.notice.application.service;

import com.joutio.bff.notice.application.aggregate.ContentNoticeAggregate;
import com.joutio.bff.notice.domain.command.DecideContentNoticeCommand;
import com.joutio.bff.notice.domain.command.SubmitContentNoticeCommand;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ClientAddress;
import com.joutio.bff.notice.domain.model.ContentNoticeRules;
import com.joutio.bff.notice.domain.model.ContentNoticeSnapshot;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.domain.port.in.DecideContentNoticeUseCase;
import com.joutio.bff.notice.domain.port.in.SearchContentNoticesUseCase;
import com.joutio.bff.notice.domain.port.in.SubmitContentNoticeUseCase;
import com.joutio.bff.notice.domain.port.out.ContentNoticeRepositoryPort;
import com.joutio.bff.notice.domain.query.ContentNotice;
import com.joutio.bff.notice.domain.query.ContentNoticeSummary;
import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Notifications de contenu illicite : réception publique (limitée par adresse IP, robots écartés), file de la
 * console, décision motivée.
 */
@Service
public class ContentNoticeService
        implements SubmitContentNoticeUseCase, DecideContentNoticeUseCase, SearchContentNoticesUseCase {

    private static final Logger logger = LoggerFactory.getLogger(ContentNoticeService.class);

    private final ContentNoticeRepositoryPort repository;
    private final Clock clock;
    private final Map<ClientAddress, Deque<Instant>> recentByAddress = new ConcurrentHashMap<>();

    public ContentNoticeService(ContentNoticeRepositoryPort repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    public ContentNoticeIdentifier submit(SubmitContentNoticeCommand command) {
        Instant now = Instant.now(clock);
        ContentNoticeAggregate notice = ContentNoticeAggregate.receive(command, now);
        if (command.trapFilled()) {
            logger.info("Notification de contenu ignorée (champ piège rempli) depuis {}", command.clientAddress().value());
            return notice.getId();
        }
        throttle(command.clientAddress(), now);
        ContentNoticeSnapshot received = notice.snapshot();
        repository.save(received);
        logger.info("Notification de contenu {} reçue ({}) pour {}",
                received.id().value(),
                received.content().category(),
                received.content().url());
        return notice.getId();
    }

    @Override
    public ContentNotice decide(DecideContentNoticeCommand command) {
        ContentNoticeSnapshot stored = repository.findById(command.noticeId())
                .orElseThrow(() -> BffError.CONTENT_NOTICE_NOT_FOUND.problem()
                        .with("noticeId", command.noticeId().value().toString()));
        ContentNoticeAggregate notice = ContentNoticeAggregate.from(stored);
        notice.decide(command, Instant.now(clock));
        ContentNoticeSnapshot decided = notice.snapshot();
        repository.save(decided);
        logger.info("Notification de contenu {} : {} par {}",
                command.noticeId().value(),
                command.outcome(),
                command.decidedBy().value());
        return ContentNotice.of(decided);
    }

    @Override
    public List<ContentNotice> search(@Nullable ContentNoticeStatus status, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.clamp(size, 1, ContentNoticeRules.MAX_PAGE_SIZE);
        return repository.findByStatus(status, safePage, safeSize).stream()
                .map(ContentNotice::of)
                .toList();
    }

    @Override
    public ContentNoticeSummary summary() {
        return new ContentNoticeSummary(repository.countByStatus(ContentNoticeStatus.RECEIVED));
    }

    private void throttle(ClientAddress address, Instant now) {
        Instant windowStart = now.minus(ContentNoticeRules.THROTTLE_WINDOW);
        Deque<Instant> recent = recentByAddress.computeIfAbsent(address, _ -> new ArrayDeque<>());
        synchronized (recent) {
            while (!recent.isEmpty() && recent.peekFirst().isBefore(windowStart)) {
                recent.pollFirst();
            }
            if (recent.size() >= ContentNoticeRules.MAX_PER_WINDOW) {
                throw BffError.CONTENT_NOTICE_TOO_MANY.problem();
            }
            recent.addLast(now);
        }
    }
}
