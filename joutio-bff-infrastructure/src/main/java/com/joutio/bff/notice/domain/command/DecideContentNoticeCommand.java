package com.joutio.bff.notice.domain.command;

import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import com.joutio.bff.notice.domain.model.ContentNoticeOutcome;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.architecture.cqrs.Command;

/** Décision motivée de la modération sur une notification ; l'action elle-même passe par son propre endpoint. */
@Command
public record DecideContentNoticeCommand(
        ContentNoticeIdentifier noticeId,
        ContentNoticeOutcome outcome,
        String reason,
        UserIdentifier decidedBy) {
}
