package com.joutio.bff.topic.application.port.out;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.bff.topic.application.aggregate.Author;
import com.joutio.bff.topic.domain.model.TopicPlan;
import com.joutio.bff.topic.domain.model.TopicQuestions;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Ce qu'une commande de l'atelier lit chez les propriétaires : l'auteur, le plan du sujet visé, ses questions. */
@SecondaryPort
public interface AuthorPort {

    /** Le joueur connecté, auteur de la commande. */
    CompletableFuture<Author> author(SessionPlayer player);

    /** Le plan du sujet ; vide pour un sujet inconnu (theme refuse ensuite la commande). */
    CompletableFuture<Optional<TopicPlan>> topicPlan(TopicIdentifier topicId);

    /** Le plan du sujet de la question ; vide pour une question inconnue. */
    CompletableFuture<Optional<TopicPlan>> questionTopicPlan(QuestionIdentifier questionId);

    CompletableFuture<TopicQuestions> questions(TopicIdentifier topicId);

    /** Le Premium effectif d'un autre joueur (membre d'équipe), tel qu'identity le juge. */
    CompletableFuture<Boolean> premium(UserIdentifier userId);
}
