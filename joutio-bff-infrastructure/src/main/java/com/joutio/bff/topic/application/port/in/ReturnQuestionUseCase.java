package com.joutio.bff.topic.application.port.in;

import com.joutio.bff.topic.domain.command.AuthorCommand.ReturnQuestionCommand;
import com.joutio.theme.domain.model.Requester;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Faire revenir une question en attente (resoumission, restauration) : elle doit retrouver une place dans son sujet. */
@PrimaryPort
public interface ReturnQuestionUseCase {

    /** Le demandeur signé, une fois le sujet non gelé et une place libre dans son plafond. */
    CompletableFuture<Requester> returnQuestion(ReturnQuestionCommand command);
}
