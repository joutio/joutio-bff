package com.joutio.bff.catalog.infrastructure.in.declaration.topic;

import com.joutio.bff.catalog.domain.declaration.Access;
import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import com.joutio.bff.catalog.domain.model.PairKey;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.AddTopicMemberRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.ApproveQuestionRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.ArchiveQuestionRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.CreateQuestionRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.CreateTopicRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.DeleteQuestionRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.DeleteTopicRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.FollowTopicRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.PublishTopicRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.ReinstateQuestionRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.RejectQuestionRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.RemoveTopicMemberRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.RestoreQuestionRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.ResubmitQuestionRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.UnfollowTopicRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.UnpublishTopicRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.UpdateQuestionContentRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.UpdateQuestionCorrectAnswerRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.UpdateQuestionImageRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.UpdateTopicBannerRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.UpdateTopicCategoryRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.UpdateTopicDescriptionRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.UpdateTopicImageRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.UpdateTopicMemberRoleRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.UpdateTopicNameRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.UpdateTopicPictogramRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.UpdateTopicTitlesRequest;
import com.joutio.bff.topic.application.port.in.CheckTopicQuotaUseCase;
import com.joutio.bff.topic.application.port.in.CreateQuestionUseCase;
import com.joutio.bff.topic.application.port.in.CreateTopicUseCase;
import com.joutio.bff.topic.application.port.in.PrepareRequesterUseCase;
import com.joutio.bff.topic.application.port.in.ReadMemberPremiumUseCase;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.player.domain.query.PlayerTopicFollow;
import com.joutio.player.domain.query.RelationQuery;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.query.QuestionReportQuery;
import com.joutio.theme.domain.query.QuestionReportThread;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicModeration;
import com.joutio.theme.domain.query.TopicPopularity;
import com.joutio.theme.domain.query.TopicQuery;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Sujets et atelier (theme) : une commande par champ. Les droits sont vérifiés par les agrégats : chaque commande
 * porte le {@link Requester} du joueur, dont le Premium est préparé sans bloquer ({@link PrepareRequesterUseCase}) ; les
 * plafonds du plan sont vérifiés avant l'envoi ({@link CheckTopicQuotaUseCase}, qui prépare alors le demandeur).
 */
@Configuration(proxyBeanMethods = false)
@PrimaryAdapter
public class TopicCatalog {

    /** Le sujet et son équipe (publique, comme des crédits : le client en tire les droits du lecteur). */
    @Bean
    SubscribableQueryDeclaration<Topic> topic() {
        return SubscribableQueryDeclaration.of("topic",
                        key -> new TopicQuery.GetTopicQuery(new TopicIdentifier(key)),
                        Topic.class)
                .access(Access.AUTHENTICATED);
    }

    @Bean
    SubscribableQueryDeclaration<TopicPopularity> topicPopularity() {
        return SubscribableQueryDeclaration.of("topic-popularity",
                        key -> new TopicQuery.GetTopicPopularityQuery(new TopicIdentifier(key)),
                        TopicPopularity.class)
                .access(Access.AUTHENTICATED);
    }

    @Bean
    SubscribableQueryDeclaration<TopicModeration> topicModeration() {
        return SubscribableQueryDeclaration.of("topic-moderation",
                        key -> new TopicQuery.GetTopicModerationQuery(new TopicIdentifier(key)),
                        TopicModeration.class)
                .access(Access.AUTHENTICATED);
    }

    /** Le suivi d'un sujet par le lecteur (player), clé {@code joueur:sujet}. */
    @Bean
    SubscribableQueryDeclaration<PlayerTopicFollow> topicFollow() {
        return SubscribableQueryDeclaration.of("topic-follow",
                        key -> {
                            PairKey pair = PairKey.parse(key);
                            return new RelationQuery.GetPlayerTopicFollowQuery(
                                    new com.joutio.player.domain.identifier.PlayerIdentifier(pair.first()),
                                    new com.joutio.player.domain.identifier.TopicIdentifier(pair.second()));
                        },
                        PlayerTopicFollow.class)
                .access(Access.VIEWER);
    }

    /** Clé {@code lecteur:question} : theme refuse un lecteur qui n'est ni créateur ni administrateur du sujet. */
    @Bean
    SubscribableQueryDeclaration<QuestionReportThread> questionReportThread() {
        return SubscribableQueryDeclaration.of("question-report-thread",
                        QuestionReportQuery.GetQuestionReportThreadQuery::new,
                        QuestionReportThread.class)
                .access(Access.VIEWER);
    }

    /** Brouillon de sujet ; un administrateur crée un sujet « Officiel ». L'id du sujet est renvoyé. */
    @Bean
    CommandDeclaration<CreateTopicRequest> createTopic(CreateTopicUseCase topics) {
        return CommandDeclaration.prepared("create-topic",
                CreateTopicRequest.class,
                (session, body) -> topics.create(body.toCommand(session)));
    }

    @Bean
    CommandDeclaration<UpdateTopicNameRequest> updateTopicName(CheckTopicQuotaUseCase quotas) {
        return editableTopicCommand("update-topic-name", UpdateTopicNameRequest.class, quotas,
                UpdateTopicNameRequest::topicId,
                UpdateTopicNameRequest::toCommand);
    }

    @Bean
    CommandDeclaration<UpdateTopicDescriptionRequest> updateTopicDescription(CheckTopicQuotaUseCase quotas) {
        return editableTopicCommand("update-topic-description", UpdateTopicDescriptionRequest.class, quotas,
                UpdateTopicDescriptionRequest::topicId,
                UpdateTopicDescriptionRequest::toCommand);
    }

    @Bean
    CommandDeclaration<UpdateTopicCategoryRequest> updateTopicCategory(CheckTopicQuotaUseCase quotas) {
        return editableTopicCommand("update-topic-category", UpdateTopicCategoryRequest.class, quotas,
                UpdateTopicCategoryRequest::topicId,
                UpdateTopicCategoryRequest::toCommand);
    }

    /** Images envoyées d'abord par {@code POST /api/media} (PNG/JPEG). */
    @Bean
    CommandDeclaration<UpdateTopicImageRequest> updateTopicImage(CheckTopicQuotaUseCase quotas) {
        return editableTopicCommand("update-topic-image", UpdateTopicImageRequest.class, quotas,
                UpdateTopicImageRequest::topicId,
                UpdateTopicImageRequest::toCommand);
    }

    @Bean
    CommandDeclaration<UpdateTopicBannerRequest> updateTopicBanner(CheckTopicQuotaUseCase quotas) {
        return editableTopicCommand("update-topic-banner", UpdateTopicBannerRequest.class, quotas,
                UpdateTopicBannerRequest::topicId,
                UpdateTopicBannerRequest::toCommand);
    }

    @Bean
    CommandDeclaration<UpdateTopicPictogramRequest> updateTopicPictogram(CheckTopicQuotaUseCase quotas) {
        return editableTopicCommand("update-topic-pictogram", UpdateTopicPictogramRequest.class, quotas,
                UpdateTopicPictogramRequest::topicId,
                UpdateTopicPictogramRequest::toCommand);
    }

    @Bean
    CommandDeclaration<UpdateTopicTitlesRequest> updateTopicTitles(CheckTopicQuotaUseCase quotas) {
        return editableTopicCommand("update-topic-titles", UpdateTopicTitlesRequest.class, quotas,
                UpdateTopicTitlesRequest::topicId,
                UpdateTopicTitlesRequest::toCommand);
    }

    /** La limite de sujets publiés du plan gratuit est vérifiée avant l'envoi. */
    @Bean
    CommandDeclaration<PublishTopicRequest> publishTopic(CheckTopicQuotaUseCase quotas) {
        return CommandDeclaration.prepared("publish-topic", PublishTopicRequest.class, (session, body) -> {
            TopicIdentifier topicId = new TopicIdentifier(body.topicId());
            return quotas.ensureCanPublish(session, topicId).thenApply(body::toCommand);
        });
    }

    /** Retrait demandé par l'auteur. */
    @Bean
    CommandDeclaration<UnpublishTopicRequest> unpublishTopic(PrepareRequesterUseCase requesters) {
        return requesterCommand("unpublish-topic", UnpublishTopicRequest.class, requesters,
                UnpublishTopicRequest::toCommand);
    }

    @Bean
    CommandDeclaration<DeleteTopicRequest> deleteTopic(PrepareRequesterUseCase requesters) {
        return requesterCommand("delete-topic", DeleteTopicRequest.class, requesters,
                DeleteTopicRequest::toCommand);
    }

    /** Le Premium du membre est préparé aussi : un administrateur doit l'avoir. */
    @Bean
    CommandDeclaration<AddTopicMemberRequest> addTopicMember(PrepareRequesterUseCase requesters,
                                                             ReadMemberPremiumUseCase premium) {
        return CommandDeclaration.prepared("add-topic-member", AddTopicMemberRequest.class, (session, body) -> {
            UserIdentifier member = new UserIdentifier(body.userId());
            return requesters.requester(session).thenCombine(
                    premium.premium(member),
                    body::toCommand);
        });
    }

    @Bean
    CommandDeclaration<UpdateTopicMemberRoleRequest> updateTopicMemberRole(PrepareRequesterUseCase requesters,
                                                                           ReadMemberPremiumUseCase premium) {
        return CommandDeclaration.prepared("update-topic-member-role", UpdateTopicMemberRoleRequest.class,
                (session, body) -> {
                    UserIdentifier member = new UserIdentifier(body.userId());
                    return requesters.requester(session).thenCombine(
                            premium.premium(member),
                            body::toCommand);
                });
    }

    @Bean
    CommandDeclaration<RemoveTopicMemberRequest> removeTopicMember(PrepareRequesterUseCase requesters) {
        return requesterCommand("remove-topic-member", RemoveTopicMemberRequest.class, requesters,
                RemoveTopicMemberRequest::toCommand);
    }

    /** Question en attente, dans les limites du plan ; un administrateur la crée en staff. L'id est renvoyé. */
    @Bean
    CommandDeclaration<CreateQuestionRequest> createQuestion(CreateQuestionUseCase questions) {
        return CommandDeclaration.prepared("create-question",
                CreateQuestionRequest.class,
                (session, body) -> questions.create(body.toCommand(session)));
    }

    @Bean
    CommandDeclaration<UpdateQuestionContentRequest> updateQuestionContent(CheckTopicQuotaUseCase quotas) {
        return editableQuestionCommand("update-question-content", UpdateQuestionContentRequest.class, quotas,
                UpdateQuestionContentRequest::questionId,
                UpdateQuestionContentRequest::toCommand);
    }

    @Bean
    CommandDeclaration<UpdateQuestionCorrectAnswerRequest> updateQuestionCorrectAnswer(CheckTopicQuotaUseCase quotas) {
        return editableQuestionCommand("update-question-correct-answer", UpdateQuestionCorrectAnswerRequest.class,
                quotas,
                UpdateQuestionCorrectAnswerRequest::questionId,
                UpdateQuestionCorrectAnswerRequest::toCommand);
    }

    @Bean
    CommandDeclaration<UpdateQuestionImageRequest> updateQuestionImage(CheckTopicQuotaUseCase quotas) {
        return editableQuestionCommand("update-question-image", UpdateQuestionImageRequest.class, quotas,
                UpdateQuestionImageRequest::questionId,
                UpdateQuestionImageRequest::toCommand);
    }

    @Bean
    CommandDeclaration<ApproveQuestionRequest> approveQuestion(PrepareRequesterUseCase requesters) {
        return requesterCommand("approve-question", ApproveQuestionRequest.class, requesters,
                ApproveQuestionRequest::toCommand);
    }

    @Bean
    CommandDeclaration<RejectQuestionRequest> rejectQuestion(PrepareRequesterUseCase requesters) {
        return requesterCommand("reject-question", RejectQuestionRequest.class, requesters,
                RejectQuestionRequest::toCommand);
    }

    /** Une question qui revient en attente compte de nouveau dans la limite du sujet. */
    @Bean
    CommandDeclaration<ResubmitQuestionRequest> resubmitQuestion(CheckTopicQuotaUseCase quotas) {
        return returningQuestionCommand("resubmit-question", ResubmitQuestionRequest.class, quotas,
                ResubmitQuestionRequest::questionId,
                ResubmitQuestionRequest::toCommand);
    }

    @Bean
    CommandDeclaration<ReinstateQuestionRequest> reinstateQuestion(PrepareRequesterUseCase requesters) {
        return requesterCommand("reinstate-question", ReinstateQuestionRequest.class, requesters,
                ReinstateQuestionRequest::toCommand);
    }

    @Bean
    CommandDeclaration<ArchiveQuestionRequest> archiveQuestion(PrepareRequesterUseCase requesters) {
        return requesterCommand("archive-question", ArchiveQuestionRequest.class, requesters,
                ArchiveQuestionRequest::toCommand);
    }

    @Bean
    CommandDeclaration<RestoreQuestionRequest> restoreQuestion(CheckTopicQuotaUseCase quotas) {
        return returningQuestionCommand("restore-question", RestoreQuestionRequest.class, quotas,
                RestoreQuestionRequest::questionId,
                RestoreQuestionRequest::toCommand);
    }

    @Bean
    CommandDeclaration<DeleteQuestionRequest> deleteQuestion(PrepareRequesterUseCase requesters) {
        return requesterCommand("delete-question", DeleteQuestionRequest.class, requesters,
                DeleteQuestionRequest::toCommand);
    }

    /** Suivi d'un sujet par le joueur connecté (player). */
    @Bean
    CommandDeclaration<FollowTopicRequest> followTopic() {
        return CommandDeclaration.of("follow-topic", FollowTopicRequest.class,
                (session, body) -> body.toCommand(session));
    }

    @Bean
    CommandDeclaration<UnfollowTopicRequest> unfollowTopic() {
        return CommandDeclaration.of("unfollow-topic", UnfollowTopicRequest.class,
                (session, body) -> body.toCommand(session));
    }

    /** Une commande dont seul le {@link Requester} est préparé. */
    private static <B> CommandDeclaration<B> requesterCommand(String name,
                                                             Class<B> bodyType,
                                                             PrepareRequesterUseCase requesters,
                                                             BiFunction<B, Requester, Object> factory) {
        return CommandDeclaration.prepared(name, bodyType, (session, body) ->
                requesters.requester(session).thenApply(requester -> factory.apply(body, requester)));
    }

    /** Une modification de sujet : un sujet publié gelé par la limite du plan gratuit ne s'édite plus. */
    private static <B> CommandDeclaration<B> editableTopicCommand(String name,
                                                                 Class<B> bodyType,
                                                                 CheckTopicQuotaUseCase quotas,
                                                                 Function<B, String> topicId,
                                                                 BiFunction<B, Requester, Object> factory) {
        return CommandDeclaration.prepared(name, bodyType, (session, body) -> {
            TopicIdentifier topic = new TopicIdentifier(topicId.apply(body));
            return quotas.ensureTopicEditable(session, topic)
                    .thenApply(requester -> factory.apply(body, requester));
        });
    }

    /** Une modification de question : refusée si son sujet est gelé. */
    private static <B> CommandDeclaration<B> editableQuestionCommand(String name,
                                                                    Class<B> bodyType,
                                                                    CheckTopicQuotaUseCase quotas,
                                                                    Function<B, String> questionId,
                                                                    BiFunction<B, Requester, Object> factory) {
        return CommandDeclaration.prepared(name, bodyType, (session, body) -> {
            QuestionIdentifier question = new QuestionIdentifier(questionId.apply(body));
            return quotas.ensureQuestionEditable(session, question)
                    .thenApply(requester -> factory.apply(body, requester));
        });
    }

    /** Une question qui revient en attente : elle doit retrouver une place dans la limite de son sujet. */
    private static <B> CommandDeclaration<B> returningQuestionCommand(String name,
                                                                     Class<B> bodyType,
                                                                     CheckTopicQuotaUseCase quotas,
                                                                     Function<B, String> questionId,
                                                                     BiFunction<B, Requester, Object> factory) {
        return CommandDeclaration.prepared(name, bodyType, (session, body) -> {
            QuestionIdentifier question = new QuestionIdentifier(questionId.apply(body));
            return quotas.ensureQuestionCanReturn(session, question)
                    .thenApply(requester -> factory.apply(body, requester));
        });
    }
}
