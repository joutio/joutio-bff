package com.joutio.bff.topic.application.port.in;

import com.joutio.bff.topic.domain.command.AuthorCommand.EditQuestionCommand;
import com.joutio.theme.domain.model.Requester;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Modifier une question : refusé si son sujet est gelé. */
@PrimaryPort
public interface EditQuestionUseCase {

    /** Le demandeur signé, une fois le sujet de la question jugé modifiable. */
    CompletableFuture<Requester> edit(EditQuestionCommand command);
}
