package com.joutio.bff.topic.application.service;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.bff.topic.application.aggregate.AuthorAggregate;
import com.joutio.bff.topic.domain.model.AuthorSnapshot;
import com.joutio.bff.topic.domain.model.TopicPlan;
import com.joutio.bff.topic.domain.model.TopicQuestions;
import com.joutio.bff.topic.domain.port.in.CheckTopicQuotaUseCase;
import com.joutio.bff.topic.domain.port.out.AuthorPort;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.Requester;
import org.jmolecules.ddd.annotation.Service;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Plafonds du plan avant une commande de l'atelier : l'auteur et le plan du sujet visé sont lus en parallèle,
 * {@link AuthorAggregate} juge et signe le demandeur. Les questions du sujet ne sont lues que pour une publication ou
 * le retour d'une question.
 */
@Service
public class TopicQuotaService implements CheckTopicQuotaUseCase {

    private final AuthorPort authors;

    public TopicQuotaService(AuthorPort authors) {
        this.authors = authors;
    }

    @Override
    public CompletableFuture<Requester> ensureCanPublish(SessionPlayer player, TopicIdentifier topicId) {
        CompletableFuture<AuthorSnapshot> author = authors.author(player);
        CompletableFuture<Optional<TopicPlan>> plan = authors.topicPlan(topicId);
        CompletableFuture<TopicQuestions> questions = authors.questions(topicId);
        return CompletableFuture.allOf(author, plan, questions).thenApply(_ ->
                AuthorAggregate.from(author.join()).publish(plan.join(), questions.join()));
    }

    @Override
    public CompletableFuture<Requester> ensureTopicEditable(SessionPlayer player, TopicIdentifier topicId) {
        CompletableFuture<AuthorSnapshot> author = authors.author(player);
        CompletableFuture<Optional<TopicPlan>> plan = authors.topicPlan(topicId);
        return author.thenCombine(plan, (snapshot, topic) -> AuthorAggregate.from(snapshot).edit(topic));
    }

    @Override
    public CompletableFuture<Requester> ensureQuestionEditable(SessionPlayer player, QuestionIdentifier questionId) {
        CompletableFuture<AuthorSnapshot> author = authors.author(player);
        CompletableFuture<Optional<TopicPlan>> plan = authors.questionTopicPlan(questionId);
        return author.thenCombine(plan, (snapshot, topic) -> AuthorAggregate.from(snapshot).edit(topic));
    }

    @Override
    public CompletableFuture<Requester> ensureQuestionCanReturn(SessionPlayer player, QuestionIdentifier questionId) {
        CompletableFuture<AuthorSnapshot> author = authors.author(player);
        CompletableFuture<Optional<TopicPlan>> plan = authors.questionTopicPlan(questionId);
        CompletableFuture<TopicQuestions> questions = plan.thenCompose(this::questionsOf);
        return CompletableFuture.allOf(author, plan, questions).thenApply(_ ->
                AuthorAggregate.from(author.join()).returnQuestion(plan.join(), questions.join()));
    }

    /** Les questions du sujet connu ; aucune pour une question inconnue. */
    private CompletableFuture<TopicQuestions> questionsOf(Optional<TopicPlan> plan) {
        if (plan.isEmpty()) {
            return CompletableFuture.completedFuture(TopicQuestions.none());
        }
        return authors.questions(plan.get().topicId());
    }
}
