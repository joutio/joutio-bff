package com.joutio.bff.topic.application.service;

import com.joutio.bff.topic.application.aggregate.Author;
import com.joutio.bff.topic.application.port.in.CreateQuestionUseCase;
import com.joutio.bff.topic.application.port.in.CreateTopicUseCase;
import com.joutio.bff.topic.application.port.in.EditQuestionUseCase;
import com.joutio.bff.topic.application.port.in.EditTopicUseCase;
import com.joutio.bff.topic.application.port.in.PublishTopicUseCase;
import com.joutio.bff.topic.application.port.in.ReadRequesterUseCase;
import com.joutio.bff.topic.application.port.in.ReturnQuestionUseCase;
import com.joutio.bff.topic.application.port.out.AuthorPort;
import com.joutio.bff.topic.domain.command.AuthorCommand.CreateQuestionCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.CreateTopicCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.EditQuestionCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.EditTopicCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.PublishTopicCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.ReturnQuestionCommand;
import com.joutio.bff.topic.domain.model.ReadRequesterQuery;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.model.Requester;
import org.jmolecules.ddd.annotation.Service;

import java.util.concurrent.CompletableFuture;

/**
 * L'auteur de l'atelier : chaque commande charge l'{@link Author} pour elle, le fait juger, et rend la commande de
 * theme qu'il a rédigée ou le demandeur qu'il a signé, que le catalogue joint à la commande relayée.
 */
@Service
public class AuthorService implements CreateTopicUseCase,
        CreateQuestionUseCase,
        PublishTopicUseCase,
        EditTopicUseCase,
        EditQuestionUseCase,
        ReturnQuestionUseCase,
        ReadRequesterUseCase {

    private final AuthorPort authors;

    public AuthorService(AuthorPort authors) {
        this.authors = authors;
    }

    @Override
    public CompletableFuture<TopicCommand.CreateTopicCommand> create(CreateTopicCommand command) {
        return authors.author(command).thenApply(author -> author.handle(command));
    }

    @Override
    public CompletableFuture<QuestionCommand.CreateQuestionCommand> create(CreateQuestionCommand command) {
        return authors.author(command).thenApply(author -> author.handle(command));
    }

    @Override
    public CompletableFuture<Requester> publish(PublishTopicCommand command) {
        return authors.author(command).thenApply(author -> author.handle(command));
    }

    @Override
    public CompletableFuture<Requester> edit(EditTopicCommand command) {
        return authors.author(command).thenApply(author -> author.handle(command));
    }

    @Override
    public CompletableFuture<Requester> edit(EditQuestionCommand command) {
        return authors.author(command).thenApply(author -> author.handle(command));
    }

    @Override
    public CompletableFuture<Requester> returnQuestion(ReturnQuestionCommand command) {
        return authors.author(command).thenApply(author -> author.handle(command));
    }

    @Override
    public CompletableFuture<Requester> requester(ReadRequesterQuery query) {
        return authors.author(query.player()).thenApply(Author::requester);
    }
}
