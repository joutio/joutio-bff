package com.joutio.bff.topic.domain.port.in;

import com.joutio.bff.shared.domain.model.Caller;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.Requester;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/**
 * Vérifier les plafonds du plan avant une commande de l'atelier, et préparer le {@link Requester} qui la signe ; le
 * staff n'y est pas soumis.
 */
@PrimaryPort
public interface CheckTopicQuotaUseCase {

    /** Publication : place libre parmi les sujets publiés du créateur, et taille du sujet. */
    CompletableFuture<Requester> ensureCanPublish(Caller caller, TopicIdentifier topicId);

    /** Modification d'un sujet : refusée si le sujet publié est gelé. */
    CompletableFuture<Requester> ensureTopicEditable(Caller caller, TopicIdentifier topicId);

    /** Modification d'une question : refusée si son sujet est gelé. */
    CompletableFuture<Requester> ensureQuestionEditable(Caller caller, QuestionIdentifier questionId);

    /** Une question revient en attente : elle compte de nouveau dans le plafond de son sujet. */
    CompletableFuture<Requester> ensureQuestionCanReturn(Caller caller, QuestionIdentifier questionId);
}
