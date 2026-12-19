package com.joutio.bff.topic.application.port.in;

import com.joutio.bff.topic.domain.command.AuthorCommand.EditTopicCommand;
import com.joutio.theme.domain.model.Requester;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Modifier un sujet : un sujet publié gelé par le plafond du plan gratuit ne s'édite plus. */
@PrimaryPort
public interface EditTopicUseCase {

    /** Le demandeur signé, une fois le sujet jugé modifiable. */
    CompletableFuture<Requester> edit(EditTopicCommand command);
}
