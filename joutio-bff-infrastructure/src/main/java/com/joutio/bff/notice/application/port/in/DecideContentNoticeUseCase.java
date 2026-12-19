package com.joutio.bff.notice.application.port.in;

import com.joutio.bff.notice.domain.command.ContentNoticeCommand.DecideContentNoticeCommand;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Décider d'une notification, depuis la console. */
@PrimaryPort
public interface DecideContentNoticeUseCase {

    /** Enregistre la décision et rend la notification ; absente : {@code 404}. */
    ContentNoticeIdentifier decide(DecideContentNoticeCommand command);
}
