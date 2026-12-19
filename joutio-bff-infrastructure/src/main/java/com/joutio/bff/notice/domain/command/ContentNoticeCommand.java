package com.joutio.bff.notice.domain.command;

import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ClientAddress;
import com.joutio.bff.notice.domain.model.ContentNoticeClaim;
import com.joutio.bff.notice.domain.model.ContentNoticeOutcome;
import com.joutio.bff.notice.domain.model.NoticedContent;
import com.joutio.bff.notice.domain.model.Notifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Les commandes d'une notification de contenu illicite. */
public sealed interface ContentNoticeCommand {

    ContentNoticeIdentifier noticeId();

    /**
     * Une notification déposée par le formulaire public. {@code trapFilled} : le champ piège, invisible pour un humain,
     * a été rempli (robot) ; {@code reporter} : le joueur connecté qui notifie depuis l'app.
     */
    @Command
    record SubmitContentNoticeCommand(
            ContentNoticeIdentifier noticeId,
            Notifier notifier,
            NoticedContent content,
            ContentNoticeClaim claim,
            boolean goodFaith,
            boolean trapFilled,
            @Nullable UserIdentifier reporter,
            ClientAddress clientAddress,
            Instant receivedAt) implements ContentNoticeCommand {
    }

    /** Décision motivée de la modération ; l'action elle-même passe par son propre endpoint. */
    @Command
    record DecideContentNoticeCommand(
            ContentNoticeIdentifier noticeId,
            ContentNoticeOutcome outcome,
            String reason,
            UserIdentifier decidedBy,
            Instant decidedAt) implements ContentNoticeCommand {
    }
}
