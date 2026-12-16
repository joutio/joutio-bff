package com.joutio.bff.notice.domain.port.in;

import com.joutio.bff.notice.domain.command.DecideContentNoticeCommand;
import com.joutio.bff.notice.domain.query.ContentNotice;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Décider d'une notification, depuis la console. */
@PrimaryPort
public interface DecideContentNoticeUseCase {

    ContentNotice decide(DecideContentNoticeCommand command);
}
