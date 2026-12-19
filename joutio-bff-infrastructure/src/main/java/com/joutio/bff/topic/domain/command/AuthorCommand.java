package com.joutio.bff.topic.domain.command;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.QuestionContents;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicDescriptions;
import com.joutio.theme.domain.model.TopicNames;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Les commandes de l'auteur : le joueur connecté agit dans l'atelier, sous les plafonds du plan du créateur du sujet.
 * L'auteur les juge et rend la commande de theme ou le demandeur signé qui l'accompagne.
 */
public sealed interface AuthorCommand {

    SessionPlayer author();

    /** Un brouillon de sujet ({@code create-topic}). */
    @Command
    record CreateTopicCommand(SessionPlayer author,
                              TopicNames names,
                              TopicDescriptions descriptions,
                              TopicCategory category,
                              @Nullable MediaUrl imageUrl,
                              Instant at) implements AuthorCommand {
    }

    /** Une question en attente sur un sujet ({@code create-question}). */
    @Command
    record CreateQuestionCommand(SessionPlayer author,
                                 TopicIdentifier topicId,
                                 QuestionContents contents,
                                 QuestionChoice correctAnswer,
                                 @Nullable MediaUrl imageUrl,
                                 Instant at) implements AuthorCommand {
    }

    /** La publication d'un sujet ({@code publish-topic}). */
    @Command
    record PublishTopicCommand(SessionPlayer author, TopicIdentifier topicId) implements AuthorCommand {
    }

    /** Une modification d'un sujet (nom, description, catégorie, images, titres). */
    @Command
    record EditTopicCommand(SessionPlayer author, TopicIdentifier topicId) implements AuthorCommand {
    }

    /** Une modification d'une question (contenu, bonne réponse, image). */
    @Command
    record EditQuestionCommand(SessionPlayer author, QuestionIdentifier questionId) implements AuthorCommand {
    }

    /** Une question qui revient en attente dans son sujet (resoumission, restauration). */
    @Command
    record ReturnQuestionCommand(SessionPlayer author, QuestionIdentifier questionId) implements AuthorCommand {
    }
}
