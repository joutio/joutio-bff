package com.joutio.bff.topic.application.port.in;

import com.joutio.bff.topic.domain.command.AuthorCommand.CreateTopicCommand;
import com.joutio.theme.domain.command.TopicCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Créer un brouillon de sujet ({@code create-topic}). */
@PrimaryPort
public interface CreateTopicUseCase {

    /** Prépare la commande de theme, avec le demandeur ; l'id du sujet est nouveau. */
    CompletableFuture<TopicCommand.CreateTopicCommand> create(CreateTopicCommand command);
}
