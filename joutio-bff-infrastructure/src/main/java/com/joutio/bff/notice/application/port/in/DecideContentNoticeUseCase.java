package com.joutio.bff.notice.application.port.in;

import com.joutio.bff.notice.domain.command.DecideContentNoticeCommand;
import com.joutio.bff.notice.domain.query.ContentNoticeEntry;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Décider d'une notification, depuis la console. */
@PrimaryPort
public interface DecideContentNoticeUseCase {

    ContentNoticeEntry decide(DecideContentNoticeCommand command);
}
