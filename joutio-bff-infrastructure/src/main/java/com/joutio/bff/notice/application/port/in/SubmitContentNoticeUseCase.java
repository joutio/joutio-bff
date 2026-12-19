package com.joutio.bff.notice.application.port.in;

import com.joutio.bff.notice.domain.command.ContentNoticeCommand.SubmitContentNoticeCommand;
import com.joutio.bff.notice.domain.identifier.ContentNoticeIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Déposer une notification de contenu illicite depuis le formulaire public. */
@PrimaryPort
public interface SubmitContentNoticeUseCase {

    /**
     * Enregistre la notification et renvoie son identifiant. Un robot (champ piège rempli) reçoit un identifiant sans
     * que rien ne soit enregistré ; au-delà de la limite d'envois par adresse : {@code 429}.
     */
    ContentNoticeIdentifier submit(SubmitContentNoticeCommand command);
}
