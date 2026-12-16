package com.joutio.bff.notice.domain.command;

import com.joutio.bff.notice.domain.model.ClientAddress;
import com.joutio.bff.notice.domain.model.ContentNoticeClaim;
import com.joutio.bff.notice.domain.model.NoticedContent;
import com.joutio.bff.notice.domain.model.Notifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

/**
 * Une notification déposée par le formulaire public. {@code trapFilled} : le champ piège, invisible pour un humain, a
 * été rempli (robot) ; {@code reporter} : le joueur connecté qui notifie depuis l'app.
 */
@Command
public record SubmitContentNoticeCommand(
        Notifier notifier,
        NoticedContent content,
        ContentNoticeClaim claim,
        boolean goodFaith,
        boolean trapFilled,
        @Nullable UserIdentifier reporter,
        ClientAddress clientAddress) {
}
