package com.joutio.bff.topic.application.service;

import com.joutio.bff.topic.application.aggregate.AuthorAggregate;
import com.joutio.bff.topic.domain.command.CreateQuestionCommand;
import com.joutio.bff.topic.domain.command.CreateTopicCommand;
import com.joutio.bff.topic.domain.model.AuthorSnapshot;
import com.joutio.bff.topic.domain.model.TopicPlan;
import com.joutio.bff.topic.domain.model.TopicQuestions;
import com.joutio.bff.topic.domain.port.in.CreateQuestionUseCase;
import com.joutio.bff.topic.domain.port.in.CreateTopicUseCase;
import com.joutio.bff.topic.domain.port.out.AuthorPort;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.command.TopicCommand;
import org.jmolecules.ddd.annotation.Service;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Atelier : préparation des créations du catalogue ({@code create-topic}, {@code create-question}, qui renvoient l'id
 * créé). L'auteur, le plan du sujet et ses questions sont lus en parallèle ; {@link AuthorAggregate} décide et rédige
 * la commande. Les droits sont vérifiés par theme, depuis le demandeur.
 */
@Service
public class TopicAuthoringService implements CreateTopicUseCase, CreateQuestionUseCase {

    private final AuthorPort authors;

    public TopicAuthoringService(AuthorPort authors) {
        this.authors = authors;
    }

    @Override
    public CompletableFuture<TopicCommand.CreateTopicCommand> create(CreateTopicCommand command) {
        return authors.author(command.caller()).thenApply(snapshot ->
                AuthorAggregate.from(snapshot).proposeTopic(command, Instant.now()));
    }

    @Override
    public CompletableFuture<QuestionCommand.CreateQuestionCommand> create(CreateQuestionCommand command) {
        CompletableFuture<AuthorSnapshot> author = authors.author(command.caller());
        CompletableFuture<Optional<TopicPlan>> plan = authors.topicPlan(command.topicId());
        CompletableFuture<TopicQuestions> questions = authors.questions(command.topicId());
        return CompletableFuture.allOf(author, plan, questions).thenApply(_ ->
                AuthorAggregate.from(author.join()).proposeQuestion(
                        command,
                        plan.join(),
                        questions.join(),
                        Instant.now()));
    }
}
