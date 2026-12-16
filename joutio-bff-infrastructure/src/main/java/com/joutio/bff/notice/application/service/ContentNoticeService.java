package com.joutio.bff.notice.application.service;

import com.joutio.bff.notice.application.aggregate.ContentNotice;
import com.joutio.bff.notice.domain.command.DecideContentNoticeCommand;
import com.joutio.bff.notice.domain.command.SubmitContentNoticeCommand;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ClientAddress;
import com.joutio.bff.notice.domain.model.ContentNoticeRules;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.application.port.in.DecideContentNoticeUseCase;
import com.joutio.bff.notice.application.port.in.SearchContentNoticesUseCase;
import com.joutio.bff.notice.application.port.in.SubmitContentNoticeUseCase;
import com.joutio.bff.notice.application.port.out.ContentNotices;
import com.joutio.bff.notice.domain.query.ContentNoticeEntry;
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

    private final ContentNotices notices;
    private final Clock clock;
    private final Map<ClientAddress, Deque<Instant>> recentByAddress = new ConcurrentHashMap<>();

    public ContentNoticeService(ContentNotices notices, Clock clock) {
        this.notices = notices;
        this.clock = clock;
    }

    @Override
    public ContentNoticeIdentifier submit(SubmitContentNoticeCommand command) {
        Instant now = Instant.now(clock);
        ContentNotice notice = ContentNotice.receive(command, now);
        if (command.trapFilled()) {
            logger.info("Notification de contenu ignorée (champ piège rempli) depuis {}", command.clientAddress().value());
            return notice.getId();
        }
        throttle(command.clientAddress(), now);
        notices.save(notice);
        logger.info("Notification de contenu {} reçue ({}) pour {}",
                notice.getId().value(),
                notice.content().category(),
                notice.content().url());
        return notice.getId();
    }

    @Override
    public ContentNoticeEntry decide(DecideContentNoticeCommand command) {
        ContentNotice notice = notices.findById(command.noticeId())
                .orElseThrow(() -> BffError.CONTENT_NOTICE_NOT_FOUND.problem()
                        .with("noticeId", command.noticeId().value().toString()));
        notice.decide(command, Instant.now(clock));
        notices.save(notice);
        logger.info("Notification de contenu {} : {} par {}",
                command.noticeId().value(),
                command.outcome(),
                command.decidedBy().value());
        return entryOf(notice);
    }

    @Override
    public List<ContentNoticeEntry> search(@Nullable ContentNoticeStatus status, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.clamp(size, 1, ContentNoticeRules.MAX_PAGE_SIZE);
        return notices.findByStatus(status, safePage, safeSize).stream()
                .map(ContentNoticeService::entryOf)
                .toList();
    }

    @Override
    public ContentNoticeSummary summary() {
        return new ContentNoticeSummary(notices.countByStatus(ContentNoticeStatus.RECEIVED));
    }

    private static ContentNoticeEntry entryOf(ContentNotice notice) {
        return ContentNoticeEntry.of(notice.getId(),
                notice.status(),
                notice.notifier(),
                notice.content(),
                notice.claim(),
                notice.reporter(),
                notice.receivedAt(),
                notice.decision());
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
