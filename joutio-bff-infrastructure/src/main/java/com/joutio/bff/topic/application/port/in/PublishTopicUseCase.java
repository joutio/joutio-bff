package com.joutio.bff.topic.application.port.in;

import com.joutio.bff.topic.domain.command.AuthorCommand.PublishTopicCommand;
import com.joutio.theme.domain.model.Requester;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Publier un sujet ({@code publish-topic}) dans les plafonds du plan de son créateur. */
@PrimaryPort
public interface PublishTopicUseCase {

    /** Le demandeur signé, une fois la place parmi les sujets publiés et le plafond de questions vérifiés. */
    CompletableFuture<Requester> publish(PublishTopicCommand command);
}
