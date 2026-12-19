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
import com.joutio.bff.topic.application.port.in.CreateQuestionUseCase;
import com.joutio.bff.topic.application.port.in.CreateTopicUseCase;
import com.joutio.bff.topic.application.port.in.EditQuestionUseCase;
import com.joutio.bff.topic.application.port.in.EditTopicUseCase;
import com.joutio.bff.topic.application.port.in.PublishTopicUseCase;
import com.joutio.bff.topic.application.port.in.ReadMemberPremiumUseCase;
import com.joutio.bff.topic.application.port.in.ReadRequesterUseCase;
import com.joutio.bff.topic.application.port.in.ReturnQuestionUseCase;
import com.joutio.bff.topic.domain.command.AuthorCommand.EditQuestionCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.EditTopicCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.PublishTopicCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.ReturnQuestionCommand;
import com.joutio.bff.topic.domain.model.ReadMemberPremiumQuery;
import com.joutio.bff.topic.domain.model.ReadRequesterQuery;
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

import java.time.Clock;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Sujets et atelier (theme) : une commande par champ. Les droits sont vérifiés par les agrégats : chaque commande
 * porte le {@link Requester} du joueur, dont le Premium est préparé sans bloquer ({@link ReadRequesterUseCase}) ; les
 * plafonds du plan sont vérifiés avant l'envoi (commandes de l'auteur, qui signent alors le demandeur).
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
    CommandDeclaration<CreateTopicRequest> createTopic(CreateTopicUseCase topics, Clock clock) {
        return CommandDeclaration.prepared("create-topic",
                CreateTopicRequest.class,
                (session, body) -> topics.create(body.toCommand(session, clock.instant())));
    }

    @Bean
    CommandDeclaration<UpdateTopicNameRequest> updateTopicName(EditTopicUseCase quotas) {
        return editableTopicCommand("update-topic-name", UpdateTopicNameRequest.class, quotas,
                UpdateTopicNameRequest::topicId,
                UpdateTopicNameRequest::toCommand);
    }

    @Bean
    CommandDeclaration<UpdateTopicDescriptionRequest> updateTopicDescription(EditTopicUseCase quotas) {
        return editableTopicCommand("update-topic-description", UpdateTopicDescriptionRequest.class, quotas,
                UpdateTopicDescriptionRequest::topicId,
                UpdateTopicDescriptionRequest::toCommand);
    }

    @Bean
    CommandDeclaration<UpdateTopicCategoryRequest> updateTopicCategory(EditTopicUseCase quotas) {
        return editableTopicCommand("update-topic-category", UpdateTopicCategoryRequest.class, quotas,
                UpdateTopicCategoryRequest::topicId,
                UpdateTopicCategoryRequest::toCommand);
    }

    /** Images envoyées d'abord par {@code POST /api/media} (PNG/JPEG). */
    @Bean
    CommandDeclaration<UpdateTopicImageRequest> updateTopicImage(EditTopicUseCase quotas) {
        return editableTopicCommand("update-topic-image", UpdateTopicImageRequest.class, quotas,
                UpdateTopicImageRequest::topicId,
                UpdateTopicImageRequest::toCommand);
    }

    @Bean
    CommandDeclaration<UpdateTopicBannerRequest> updateTopicBanner(EditTopicUseCase quotas) {
        return editableTopicCommand("update-topic-banner", UpdateTopicBannerRequest.class, quotas,
                UpdateTopicBannerRequest::topicId,
                UpdateTopicBannerRequest::toCommand);
    }

    @Bean
    CommandDeclaration<UpdateTopicPictogramRequest> updateTopicPictogram(EditTopicUseCase quotas) {
        return editableTopicCommand("update-topic-pictogram", UpdateTopicPictogramRequest.class, quotas,
                UpdateTopicPictogramRequest::topicId,
                UpdateTopicPictogramRequest::toCommand);
    }

    @Bean
    CommandDeclaration<UpdateTopicTitlesRequest> updateTopicTitles(EditTopicUseCase quotas) {
        return editableTopicCommand("update-topic-titles", UpdateTopicTitlesRequest.class, quotas,
                UpdateTopicTitlesRequest::topicId,
                UpdateTopicTitlesRequest::toCommand);
    }

    /** La limite de sujets publiés du plan gratuit est vérifiée avant l'envoi. */
    @Bean
    CommandDeclaration<PublishTopicRequest> publishTopic(PublishTopicUseCase quotas) {
        return CommandDeclaration.prepared("publish-topic", PublishTopicRequest.class, (session, body) -> {
            TopicIdentifier topicId = new TopicIdentifier(body.topicId());
            return quotas.publish(new PublishTopicCommand(session, topicId)).thenApply(body::toCommand);
        });
    }

    /** Retrait demandé par l'auteur. */
    @Bean
    CommandDeclaration<UnpublishTopicRequest> unpublishTopic(ReadRequesterUseCase requesters) {
        return requesterCommand("unpublish-topic", UnpublishTopicRequest.class, requesters,
                UnpublishTopicRequest::toCommand);
    }

    @Bean
    CommandDeclaration<DeleteTopicRequest> deleteTopic(ReadRequesterUseCase requesters) {
        return requesterCommand("delete-topic", DeleteTopicRequest.class, requesters,
                DeleteTopicRequest::toCommand);
    }

    /** Le Premium du membre est préparé aussi : un administrateur doit l'avoir. */
    @Bean
    CommandDeclaration<AddTopicMemberRequest> addTopicMember(ReadRequesterUseCase requesters,
                                                             ReadMemberPremiumUseCase premium) {
        return CommandDeclaration.prepared("add-topic-member", AddTopicMemberRequest.class, (session, body) -> {
            UserIdentifier member = new UserIdentifier(body.userId());
            return requesters.requester(new ReadRequesterQuery(session)).thenCombine(
                    premium.premium(new ReadMemberPremiumQuery(member)),
                    body::toCommand);
        });
    }

    @Bean
    CommandDeclaration<UpdateTopicMemberRoleRequest> updateTopicMemberRole(ReadRequesterUseCase requesters,
                                                                           ReadMemberPremiumUseCase premium) {
        return CommandDeclaration.prepared("update-topic-member-role", UpdateTopicMemberRoleRequest.class,
                (session, body) -> {
                    UserIdentifier member = new UserIdentifier(body.userId());
                    return requesters.requester(new ReadRequesterQuery(session)).thenCombine(
                            premium.premium(new ReadMemberPremiumQuery(member)),
                            body::toCommand);
                });
    }

    @Bean
    CommandDeclaration<RemoveTopicMemberRequest> removeTopicMember(ReadRequesterUseCase requesters) {
        return requesterCommand("remove-topic-member", RemoveTopicMemberRequest.class, requesters,
                RemoveTopicMemberRequest::toCommand);
    }

    /** Question en attente, dans les limites du plan ; un administrateur la crée en staff. L'id est renvoyé. */
    @Bean
    CommandDeclaration<CreateQuestionRequest> createQuestion(CreateQuestionUseCase questions, Clock clock) {
        return CommandDeclaration.prepared("create-question",
                CreateQuestionRequest.class,
                (session, body) -> questions.create(body.toCommand(session, clock.instant())));
    }

    @Bean
    CommandDeclaration<UpdateQuestionContentRequest> updateQuestionContent(EditQuestionUseCase quotas) {
        return editableQuestionCommand("update-question-content", UpdateQuestionContentRequest.class, quotas,
                UpdateQuestionContentRequest::questionId,
                UpdateQuestionContentRequest::toCommand);
    }

    @Bean
    CommandDeclaration<UpdateQuestionCorrectAnswerRequest> updateQuestionCorrectAnswer(EditQuestionUseCase quotas) {
        return editableQuestionCommand("update-question-correct-answer", UpdateQuestionCorrectAnswerRequest.class,
                quotas,
                UpdateQuestionCorrectAnswerRequest::questionId,
                UpdateQuestionCorrectAnswerRequest::toCommand);
    }

    @Bean
    CommandDeclaration<UpdateQuestionImageRequest> updateQuestionImage(EditQuestionUseCase quotas) {
        return editableQuestionCommand("update-question-image", UpdateQuestionImageRequest.class, quotas,
                UpdateQuestionImageRequest::questionId,
                UpdateQuestionImageRequest::toCommand);
    }

    @Bean
    CommandDeclaration<ApproveQuestionRequest> approveQuestion(ReadRequesterUseCase requesters) {
        return requesterCommand("approve-question", ApproveQuestionRequest.class, requesters,
                ApproveQuestionRequest::toCommand);
    }

    @Bean
    CommandDeclaration<RejectQuestionRequest> rejectQuestion(ReadRequesterUseCase requesters) {
        return requesterCommand("reject-question", RejectQuestionRequest.class, requesters,
                RejectQuestionRequest::toCommand);
    }

    /** Une question qui revient en attente compte de nouveau dans la limite du sujet. */
    @Bean
    CommandDeclaration<ResubmitQuestionRequest> resubmitQuestion(ReturnQuestionUseCase quotas) {
        return returningQuestionCommand("resubmit-question", ResubmitQuestionRequest.class, quotas,
                ResubmitQuestionRequest::questionId,
                ResubmitQuestionRequest::toCommand);
    }

    @Bean
    CommandDeclaration<ReinstateQuestionRequest> reinstateQuestion(ReadRequesterUseCase requesters) {
        return requesterCommand("reinstate-question", ReinstateQuestionRequest.class, requesters,
                ReinstateQuestionRequest::toCommand);
    }

    @Bean
    CommandDeclaration<ArchiveQuestionRequest> archiveQuestion(ReadRequesterUseCase requesters) {
        return requesterCommand("archive-question", ArchiveQuestionRequest.class, requesters,
                ArchiveQuestionRequest::toCommand);
    }

    @Bean
    CommandDeclaration<RestoreQuestionRequest> restoreQuestion(ReturnQuestionUseCase quotas) {
        return returningQuestionCommand("restore-question", RestoreQuestionRequest.class, quotas,
                RestoreQuestionRequest::questionId,
                RestoreQuestionRequest::toCommand);
    }

    @Bean
    CommandDeclaration<DeleteQuestionRequest> deleteQuestion(ReadRequesterUseCase requesters) {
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
                                                             ReadRequesterUseCase requesters,
                                                             BiFunction<B, Requester, Object> factory) {
        return CommandDeclaration.prepared(name, bodyType, (session, body) ->
                requesters.requester(new ReadRequesterQuery(session)).thenApply(requester -> factory.apply(body, requester)));
    }

    /** Une modification de sujet : un sujet publié gelé par la limite du plan gratuit ne s'édite plus. */
    private static <B> CommandDeclaration<B> editableTopicCommand(String name,
                                                                 Class<B> bodyType,
                                                                 EditTopicUseCase quotas,
                                                                 Function<B, String> topicId,
                                                                 BiFunction<B, Requester, Object> factory) {
        return CommandDeclaration.prepared(name, bodyType, (session, body) -> {
            TopicIdentifier topic = new TopicIdentifier(topicId.apply(body));
            return quotas.edit(new EditTopicCommand(session, topic))
                    .thenApply(requester -> factory.apply(body, requester));
        });
    }

    /** Une modification de question : refusée si son sujet est gelé. */
    private static <B> CommandDeclaration<B> editableQuestionCommand(String name,
                                                                    Class<B> bodyType,
                                                                    EditQuestionUseCase quotas,
                                                                    Function<B, String> questionId,
                                                                    BiFunction<B, Requester, Object> factory) {
        return CommandDeclaration.prepared(name, bodyType, (session, body) -> {
            QuestionIdentifier question = new QuestionIdentifier(questionId.apply(body));
            return quotas.edit(new EditQuestionCommand(session, question))
                    .thenApply(requester -> factory.apply(body, requester));
        });
    }

    /** Une question qui revient en attente : elle doit retrouver une place dans la limite de son sujet. */
    private static <B> CommandDeclaration<B> returningQuestionCommand(String name,
                                                                     Class<B> bodyType,
                                                                     ReturnQuestionUseCase quotas,
                                                                     Function<B, String> questionId,
                                                                     BiFunction<B, Requester, Object> factory) {
        return CommandDeclaration.prepared(name, bodyType, (session, body) -> {
            QuestionIdentifier question = new QuestionIdentifier(questionId.apply(body));
            return quotas.returnQuestion(new ReturnQuestionCommand(session, question))
                    .thenApply(requester -> factory.apply(body, requester));
        });
    }
}
