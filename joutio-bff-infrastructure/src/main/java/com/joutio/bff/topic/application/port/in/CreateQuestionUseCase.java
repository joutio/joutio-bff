package com.joutio.bff.topic.application.port.in;

import com.joutio.bff.topic.domain.command.AuthorCommand.CreateQuestionCommand;
import com.joutio.theme.domain.command.QuestionCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Créer une question dans un sujet ({@code create-question}). */
@PrimaryPort
public interface CreateQuestionUseCase {

    /** Vérifie le plafond du sujet (sauf pour le staff) et prépare la commande de theme. */
    CompletableFuture<QuestionCommand.CreateQuestionCommand> create(CreateQuestionCommand command);
}
