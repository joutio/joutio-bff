package com.joutio.bff.topic.application.aggregate;

import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.topic.domain.command.AuthorCommand.CreateQuestionCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.CreateTopicCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.EditQuestionCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.EditTopicCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.PublishTopicCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.ReturnQuestionCommand;
import com.joutio.bff.topic.domain.model.CreationLimits;
import com.joutio.bff.topic.domain.model.TopicPlan;
import com.joutio.bff.topic.domain.model.TopicQuestions;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.model.TopicTitles;
import org.jmolecules.ddd.types.AggregateRoot;

import java.util.Optional;
import java.util.UUID;

/**
 * Un auteur de l'atelier : il juge ses commandes ({@code handle}) et signe celles de theme ({@link Requester}, avec
 * son Premium ; un administrateur en staff), sous les plafonds du plan du créateur du sujet
 * (premium/specs/entitlements.md § 4-5) :
 *
 * <ul>
 *   <li><b>Sujets publiés</b> par créateur, vérifiés à la publication ; les brouillons restent libres.</li>
 *   <li><b>Questions par sujet</b>, selon le plan du créateur du sujet, quel que soit l'auteur.</li>
 *   <li><b>Gel</b> : un créateur non Premium qui dépasse le plafond gratuit de sujets publiés ne peut plus modifier
 *       ses sujets publiés ni leurs questions, jusqu'à dépublier ou repasser Premium. Rien n'est dépublié d'office.</li>
 * </ul>
 *
 * <p>Le staff n'est soumis à aucun plafond ; un sujet du compte système ou inconnu non plus (theme refuse ensuite la
 * commande). Son état est chargé pour la commande : son Premium (identity), s'il agit en staff (rôle
 * {@code ROLE_ADMIN} du jeton), les plafonds de création du BFF, et le sujet que vise la commande : son plan (vide pour
 * un sujet inconnu ou une commande qui n'en vise pas) et ses questions. Il n'est pas enregistré.</p>
 */
public final class Author implements AggregateRoot<Author, UserIdentifier> {

    private final UserIdentifier id;
    private final boolean premium;
    private final boolean staff;
    private final CreationLimits limits;
    private final Optional<TopicPlan> plan;
    private final TopicQuestions questions;

    private Author(UserIdentifier id,
                   boolean premium,
                   boolean staff,
                   CreationLimits limits,
                   Optional<TopicPlan> plan,
                   TopicQuestions questions) {
        this.id = id;
        this.premium = premium;
        this.staff = staff;
        this.limits = limits;
        this.plan = plan;
        this.questions = questions;
    }

    /**
     * L'auteur, tel que le jeton et le compte du joueur connecté le décrivent, avec les plafonds du BFF, le plan du
     * sujet visé et ses questions.
     */
    public static Author restore(UserIdentifier id,
                                 boolean premium,
                                 boolean staff,
                                 CreationLimits limits,
                                 Optional<TopicPlan> plan,
                                 TopicQuestions questions) {
        return new Author(id, premium, staff, limits, plan, questions);
    }

    /** Le demandeur des commandes et lectures de theme, qui juge les droits. */
    public Requester requester() {
        PlayerIdentifier playerId = new PlayerIdentifier(id.value());
        if (staff) {
            return Requester.staff(playerId);
        }
        return Requester.player(playerId, premium);
    }

    /** Un brouillon de sujet, sans plafond ; le staff crée un sujet « Officiel ». */
    public TopicCommand.CreateTopicCommand handle(CreateTopicCommand command) {
        return new TopicCommand.CreateTopicCommand(
                new TopicIdentifier(UUID.randomUUID().toString()),
                requester(),
                command.names(),
                command.descriptions(),
                command.category(),
                command.imageUrl(),
                null,
                TopicTitles.NONE,
                staff,
                command.at());
    }

    /** Une question en attente : sujet non gelé et place libre dans le plafond de son créateur. */
    public QuestionCommand.CreateQuestionCommand handle(CreateQuestionCommand command) {
        requireRoomForAQuestion();
        return new QuestionCommand.CreateQuestionCommand(
                new QuestionIdentifier(UUID.randomUUID().toString()),
                requester(),
                command.topicId(),
                command.contents(),
                command.correctAnswer(),
                command.imageUrl(),
                command.at());
    }

    /** Publication : place libre parmi les sujets publiés du créateur, et sujet dans le plafond de questions. */
    public Requester handle(PublishTopicCommand command) {
        bindingPlan().ifPresent(topic -> {
            int maxTopics = limits.maxPublishedTopics(topic.creatorPremium());
            if (topic.otherPublishedTopics() >= maxTopics) {
                throw BffError.TOPIC_QUOTA_EXCEEDED.problem().with("limit", maxTopics);
            }
            int maxQuestions = limits.maxQuestionsPerTopic(topic.creatorPremium());
            if (questions.counted() > maxQuestions) {
                throw BffError.QUESTION_QUOTA_EXCEEDED.problem().with("limit", maxQuestions);
            }
        });
        return requester();
    }

    /** Modification d'un sujet : refusée si le sujet publié est gelé. */
    public Requester handle(EditTopicCommand command) {
        bindingPlan().ifPresent(this::requireNotFrozen);
        return requester();
    }

    /** Modification d'une question : refusée si son sujet publié est gelé. */
    public Requester handle(EditQuestionCommand command) {
        bindingPlan().ifPresent(this::requireNotFrozen);
        return requester();
    }

    /** Une question revient en attente : sujet non gelé et place libre dans le plafond de son créateur. */
    public Requester handle(ReturnQuestionCommand command) {
        requireRoomForAQuestion();
        return requester();
    }

    @Override
    public UserIdentifier getId() {
        return id;
    }

    /** Les plafonds s'appliquent hors staff, à un sujet connu qui n'est pas du compte système. */
    private Optional<TopicPlan> bindingPlan() {
        if (staff) {
            return Optional.empty();
        }
        return plan.filter(topic -> !topic.exempt());
    }

    private void requireRoomForAQuestion() {
        bindingPlan().ifPresent(topic -> {
            requireNotFrozen(topic);
            int limit = limits.maxQuestionsPerTopic(topic.creatorPremium());
            if (questions.counted() >= limit) {
                throw BffError.QUESTION_QUOTA_EXCEEDED.problem().with("limit", limit);
            }
        });
    }

    private void requireNotFrozen(TopicPlan topic) {
        if (topic.creatorPremium() || !topic.published()) {
            return;
        }
        int freeLimit = limits.maxPublishedTopics(false);
        if (topic.creatorPublishedTopics() > freeLimit) {
            throw BffError.TOPIC_OVER_QUOTA.problem()
                    .with("topicId", topic.topicId().value())
                    .with("limit", freeLimit)
                    .with("published", topic.creatorPublishedTopics());
        }
    }
}
