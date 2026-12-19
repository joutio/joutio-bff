package com.joutio.bff.notice.application.service;

import com.joutio.bff.notice.application.aggregate.ContentNotice;
import com.joutio.bff.notice.application.port.in.DecideContentNoticeUseCase;
import com.joutio.bff.notice.application.port.in.ReadContentNoticeUseCase;
import com.joutio.bff.notice.application.port.in.SearchContentNoticesUseCase;
import com.joutio.bff.notice.application.port.in.SubmitContentNoticeUseCase;
import com.joutio.bff.notice.application.port.in.SummarizeContentNoticesUseCase;
import com.joutio.bff.notice.application.port.out.ContentNotices;
import com.joutio.bff.notice.application.port.out.NoticeEventPort;
import com.joutio.bff.notice.domain.command.ContentNoticeCommand.DecideContentNoticeCommand;
import com.joutio.bff.notice.domain.command.ContentNoticeCommand.SubmitContentNoticeCommand;
import com.joutio.bff.notice.domain.event.ContentNoticeEvent;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ClientAddress;
import com.joutio.bff.notice.domain.model.ContentNoticeRules;
import com.joutio.bff.notice.domain.model.ContentNoticeStatus;
import com.joutio.bff.notice.domain.model.ReadContentNoticeQuery;
import com.joutio.bff.notice.domain.model.SearchContentNoticesQuery;
import com.joutio.bff.notice.domain.query.ContentNoticeEntry;
import com.joutio.bff.notice.domain.query.ContentNoticeSummary;
import com.joutio.bff.shared.application.support.AggregateCommandLoop;
import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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
public class ContentNoticeService implements SubmitContentNoticeUseCase, DecideContentNoticeUseCase,
        ReadContentNoticeUseCase, SearchContentNoticesUseCase, SummarizeContentNoticesUseCase {

    private static final Logger logger = LoggerFactory.getLogger(ContentNoticeService.class);

    private final ContentNotices notices;
    private final AggregateCommandLoop<ContentNotice, ContentNoticeIdentifier, ContentNoticeEvent> loop;
    private final Map<ClientAddress, Deque<Instant>> recentByAddress = new ConcurrentHashMap<>();

    public ContentNoticeService(ContentNotices notices, NoticeEventPort events) {
        this.notices = notices;
        this.loop = new AggregateCommandLoop<>(this::require, notices::save, ContentNotice::pendingEvents,
                events::publish);
    }

    @Override
    public ContentNoticeIdentifier submit(SubmitContentNoticeCommand command) {
        ContentNotice notice = ContentNotice.receive(command);
        if (command.trapFilled()) {
            logger.info("Notification de contenu ignorée (champ piège rempli) depuis {}", command.clientAddress().value());
            return notice.getId();
        }
        throttle(command.clientAddress(), command.receivedAt());
        loop.create(notice);
        logger.info("Notification de contenu {} reçue ({}) pour {}",
                notice.getId(),
                notice.content().category(),
                notice.content().url());
        return notice.getId();
    }

    @Override
    public ContentNoticeIdentifier decide(DecideContentNoticeCommand command) {
        ContentNoticeIdentifier noticeId = loop.execute(command.noticeId(), notice -> notice.handle(command));
        logger.info("Notification de contenu {} : {} par {}", noticeId, command.outcome(), command.decidedBy().value());
        return noticeId;
    }

    @Override
    public ContentNoticeEntry read(ReadContentNoticeQuery query) {
        return entryOf(require(query.noticeId()));
    }

    @Override
    public List<ContentNoticeEntry> search(SearchContentNoticesQuery query) {
        return notices.search(query).stream().map(ContentNoticeService::entryOf).toList();
    }

    @Override
    public ContentNoticeSummary summary() {
        return new ContentNoticeSummary(notices.countByStatus(ContentNoticeStatus.RECEIVED));
    }

    private ContentNotice require(ContentNoticeIdentifier noticeId) {
        return notices.findById(noticeId)
                .orElseThrow(() -> BffError.CONTENT_NOTICE_NOT_FOUND.problem().with("noticeId", noticeId.toString()));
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
