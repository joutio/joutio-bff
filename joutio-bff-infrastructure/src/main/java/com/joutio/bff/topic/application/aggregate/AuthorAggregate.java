package com.joutio.bff.topic.application.aggregate;

import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.topic.domain.command.CreateQuestionCommand;
import com.joutio.bff.topic.domain.command.CreateTopicCommand;
import com.joutio.bff.topic.domain.model.AuthorSnapshot;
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

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Un auteur de l'atelier : il signe les commandes de theme ({@link Requester}, avec son Premium ; un administrateur en
 * staff) et respecte les plafonds du plan du créateur du sujet (premium/specs/entitlements.md § 4-5) :
 *
 * <ul>
 *   <li><b>Sujets publiés</b> par créateur, vérifiés à la publication ; les brouillons restent libres.</li>
 *   <li><b>Questions par sujet</b>, selon le plan du créateur du sujet, quel que soit l'auteur.</li>
 *   <li><b>Gel</b> : un créateur non Premium qui dépasse le plafond gratuit de sujets publiés ne peut plus modifier
 *       ses sujets publiés ni leurs questions, jusqu'à dépublier ou repasser Premium. Rien n'est dépublié d'office.</li>
 * </ul>
 *
 * <p>Le staff n'est soumis à aucun plafond ; un sujet du compte système ou inconnu non plus (theme refuse ensuite la
 * commande). Reconstruit depuis un {@link AuthorSnapshot}, il n'est pas enregistré.</p>
 */
public final class AuthorAggregate implements AggregateRoot<AuthorAggregate, UserIdentifier> {

    private final UserIdentifier id;
    private final boolean premium;
    private final boolean staff;
    private final CreationLimits limits;

    private AuthorAggregate(AuthorSnapshot snapshot) {
        this.id = snapshot.authorId();
        this.premium = snapshot.premium();
        this.staff = snapshot.staff();
        this.limits = snapshot.limits();
    }

    /** Reprend l'auteur lu chez les propriétaires de ses données. */
    public static AuthorAggregate from(AuthorSnapshot snapshot) {
        return new AuthorAggregate(snapshot);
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
    public TopicCommand.CreateTopicCommand proposeTopic(CreateTopicCommand command, Instant at) {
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
                at);
    }

    /** Une question en attente : sujet non gelé et place libre dans le plafond de son créateur. */
    public QuestionCommand.CreateQuestionCommand proposeQuestion(CreateQuestionCommand command,
                                                                 Optional<TopicPlan> plan,
                                                                 TopicQuestions questions,
                                                                 Instant at) {
        Requester requester = returnQuestion(plan, questions);
        return new QuestionCommand.CreateQuestionCommand(
                new QuestionIdentifier(UUID.randomUUID().toString()),
                requester,
                command.topicId(),
                command.contents(),
                command.correctAnswer(),
                command.imageUrl(),
                at);
    }

    /** Publication : place libre parmi les sujets publiés du créateur, et sujet dans le plafond de questions. */
    public Requester publish(Optional<TopicPlan> plan, TopicQuestions questions) {
        if (boundBy(plan)) {
            TopicPlan topic = plan.orElseThrow();
            int maxTopics = limits.maxPublishedTopics(topic.creatorPremium());
            if (topic.otherPublishedTopics() >= maxTopics) {
                throw BffError.TOPIC_QUOTA_EXCEEDED.problem().with("limit", maxTopics);
            }
            int maxQuestions = limits.maxQuestionsPerTopic(topic.creatorPremium());
            if (questions.counted() > maxQuestions) {
                throw BffError.QUESTION_QUOTA_EXCEEDED.problem().with("limit", maxQuestions);
            }
        }
        return requester();
    }

    /** Modification d'un sujet ou d'une de ses questions : refusée si le sujet publié est gelé. */
    public Requester edit(Optional<TopicPlan> plan) {
        if (boundBy(plan)) {
            requireNotFrozen(plan.orElseThrow());
        }
        return requester();
    }

    /**
     * Une question rejoint le sujet (création, resoumission, restauration) : sujet non gelé et place libre dans le
     * plafond de son créateur.
     */
    public Requester returnQuestion(Optional<TopicPlan> plan, TopicQuestions questions) {
        if (boundBy(plan)) {
            TopicPlan topic = plan.orElseThrow();
            requireNotFrozen(topic);
            int limit = limits.maxQuestionsPerTopic(topic.creatorPremium());
            if (questions.counted() >= limit) {
                throw BffError.QUESTION_QUOTA_EXCEEDED.problem().with("limit", limit);
            }
        }
        return requester();
    }

    public AuthorSnapshot snapshot() {
        return new AuthorSnapshot(id, premium, staff, limits);
    }

    @Override
    public UserIdentifier getId() {
        return id;
    }

    /** Les plafonds s'appliquent hors staff, à un sujet connu qui n'est pas du compte système. */
    private boolean boundBy(Optional<TopicPlan> plan) {
        if (staff) {
            return false;
        }
        return plan.filter(topic -> !topic.exempt()).isPresent();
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
