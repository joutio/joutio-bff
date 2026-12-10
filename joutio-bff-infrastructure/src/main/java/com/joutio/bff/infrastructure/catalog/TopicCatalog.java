package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.PremiumAccessPolicy;
import com.joutio.bff.application.QuestionReportService;
import com.joutio.bff.application.Requesters;
import com.joutio.bff.application.TopicAuthoringService;
import com.joutio.bff.application.TopicCreationLimitPolicy;
import com.joutio.bff.application.UserReportService;
import com.joutio.bff.application.command.Caller;
import com.joutio.bff.application.command.Command;
import com.joutio.bff.application.query.Access;
import com.joutio.bff.application.query.PairKey;
import com.joutio.bff.application.query.Query;
import com.joutio.bff.infrastructure.in.api.request.CreateQuestionRequest;
import com.joutio.bff.infrastructure.in.api.request.CreateTopicRequest;
import com.joutio.bff.infrastructure.in.api.request.QuestionContentRequest;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.command.PlayerTopicFollowCommand.FollowTopicCommand;
import com.joutio.player.domain.command.PlayerTopicFollowCommand.UnfollowTopicCommand;
import com.joutio.player.domain.event.PlayerTopicFollowEvent;
import com.joutio.player.domain.query.PlayerTopicFollow;
import com.joutio.player.domain.query.RelationQuery;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.event.QuestionReportEvent;
import com.joutio.theme.domain.event.TopicEvent;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.ModerationNote;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicDescription;
import com.joutio.theme.domain.model.TopicName;
import com.joutio.theme.domain.model.TopicTeamRole;
import com.joutio.theme.domain.model.TopicTierTitles;
import com.joutio.theme.domain.model.TopicTitle;
import com.joutio.theme.domain.model.TopicTitleTier;
import com.joutio.theme.domain.model.TopicUnpublishReason;
import com.joutio.theme.domain.query.QuestionReportQuery;
import com.joutio.theme.domain.query.QuestionReportThread;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicModeration;
import com.joutio.theme.domain.query.TopicModerationEvent;
import com.joutio.theme.domain.query.TopicPopularity;
import com.joutio.theme.domain.query.TopicPopularityEvent;
import com.joutio.theme.domain.query.TopicQuery;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Sujets et atelier (theme) : une commande par champ. Les droits sont vérifiés par les agrégats : chaque commande
 * porte le {@link Requester} du joueur, dont le Premium est préparé sans bloquer ({@link Requesters}).
 */
@Configuration(proxyBeanMethods = false)
public class TopicCatalog {

    /** Corps d'une commande qui ne vise qu'un sujet. */
    public record TopicRequest(@NotBlank String topicId) {
    }

    /** Corps d'une commande qui ne vise qu'une question, avec une note facultative. */
    public record QuestionRequest(@NotBlank String questionId,
                                  @Nullable @Size(max = ModerationNote.MAX_LENGTH) String note) {
    }

    public record TopicNameRequest(@NotBlank String topicId,
                                   @NotNull Language language,
                                   @NotBlank @Size(max = TopicName.MAX_LENGTH) String name) {
    }

    /** {@code description} absente ou vide : retire la description de cette langue. */
    public record TopicDescriptionRequest(@NotBlank String topicId,
                                          @NotNull Language language,
                                          @Nullable @Size(max = TopicDescription.MAX_LENGTH) String description) {
    }

    public record TopicCategoryRequest(@NotBlank String topicId, @NotNull TopicCategory category) {
    }

    /** {@code url} absente ou vide : efface l'image. */
    public record TopicMediaRequest(@NotBlank String topicId, @Nullable @Size(max = MediaUrl.MAX_LENGTH) String url) {
    }

    /** Libellés par palier dans une langue ; vide : le repli « Palier · Sujet ». */
    public record TopicTitlesRequest(@NotBlank String topicId,
                                     @NotNull Language language,
                                     @NotNull Map<TopicTitleTier, @Size(max = TopicTitle.MAX_LENGTH) String> titles) {
    }

    public record TopicMemberRequest(@NotBlank String topicId, @NotBlank String userId, @NotNull TopicTeamRole role) {
    }

    public record RemoveTopicMemberRequest(@NotBlank String topicId, @NotBlank String userId) {
    }

    /** Le contenu d'une langue, ajouté ou remplacé en entier. */
    public record QuestionContentUpdateRequest(@NotBlank String questionId, @NotNull @Valid QuestionContentRequest content) {
    }

    public record QuestionCorrectAnswerRequest(@NotBlank String questionId, @NotNull QuestionChoice correctAnswer) {
    }

    /** {@code imageUrl} absente ou vide : efface l'image. */
    public record QuestionImageRequest(@NotBlank String questionId,
                                       @Nullable @Size(max = MediaUrl.MAX_LENGTH) String imageUrl) {
    }

    public record RejectQuestionRequest(@NotBlank String questionId,
                                        @NotBlank @Size(max = ModerationNote.MAX_LENGTH) String reason) {
    }

    /** Le sujet et son équipe (publique, comme des crédits : le client en tire les droits du lecteur). */
    @Bean
    Query<Topic, TopicEvent> topic() {
        return Query.events("topic",
                        key -> new TopicQuery.GetTopicQuery(new TopicIdentifier(key)),
                        Topic.class,
                        Topic::version,
                        TopicEvent.class)
                .access(Access.AUTHENTICATED);
    }

    @Bean
    Query<TopicPopularity, TopicPopularityEvent> topicPopularity() {
        return Query.events("topic-popularity",
                        key -> new TopicQuery.GetTopicPopularityQuery(new TopicIdentifier(key)),
                        TopicPopularity.class,
                        TopicPopularity::version,
                        TopicPopularityEvent.class)
                .access(Access.AUTHENTICATED);
    }

    @Bean
    Query<TopicModeration, TopicModerationEvent> topicModeration() {
        return Query.events("topic-moderation",
                        key -> new TopicQuery.GetTopicModerationQuery(new TopicIdentifier(key)),
                        TopicModeration.class,
                        TopicModeration::version,
                        TopicModerationEvent.class)
                .access(Access.AUTHENTICATED);
    }

    /** Le suivi d'un sujet par le lecteur (player), clé {@code joueur:sujet}. */
    @Bean
    Query<PlayerTopicFollow, PlayerTopicFollowEvent> topicFollow() {
        return Query.events("topic-follow",
                        key -> {
                            PairKey pair = PairKey.parse(key);
                            return new RelationQuery.GetPlayerTopicFollowQuery(
                                    new com.joutio.player.domain.identifier.PlayerIdentifier(pair.first()),
                                    new com.joutio.player.domain.identifier.TopicIdentifier(pair.second()));
                        },
                        PlayerTopicFollow.class,
                        PlayerTopicFollow::version,
                        PlayerTopicFollowEvent.class)
                .access(Access.VIEWER);
    }

    /** Clé {@code lecteur:question} : theme refuse un lecteur qui n'est ni créateur ni administrateur du sujet. */
    @Bean
    Query<QuestionReportThread, QuestionReportEvent> questionReportThread() {
        return Query.events("question-report-thread",
                        QuestionReportQuery.GetQuestionReportThreadQuery::new,
                        QuestionReportThread.class,
                        QuestionReportThread::version,
                        QuestionReportEvent.class)
                .access(Access.VIEWER);
    }

    /** Brouillon de sujet ; un administrateur crée un sujet « Officiel ». L'id du sujet est renvoyé. */
    @Bean
    Command<CreateTopicRequest> createTopic(TopicAuthoringService authoring) {
        return Command.preparedFor("create-topic", CreateTopicRequest.class, authoring::create);
    }

    @Bean
    Command<TopicNameRequest> updateTopicName(Requesters requesters, TopicCreationLimitPolicy limits) {
        return editableTopicCommand("update-topic-name", TopicNameRequest.class, requesters, limits,
                TopicNameRequest::topicId,
                (body, requester) -> new TopicCommand.UpdateTopicNameCommand(
                        new TopicIdentifier(body.topicId()),
                        requester,
                        body.language(),
                        new TopicName(body.name()),
                        Instant.now()));
    }

    @Bean
    Command<TopicDescriptionRequest> updateTopicDescription(Requesters requesters, TopicCreationLimitPolicy limits) {
        return editableTopicCommand("update-topic-description", TopicDescriptionRequest.class, requesters, limits,
                TopicDescriptionRequest::topicId,
                (body, requester) -> {
                    TopicDescription description = null;
                    if (body.description() != null && !body.description().isBlank()) {
                        description = new TopicDescription(body.description());
                    }
                    return new TopicCommand.UpdateTopicDescriptionCommand(
                            new TopicIdentifier(body.topicId()),
                            requester,
                            body.language(),
                            description,
                            Instant.now());
                });
    }

    @Bean
    Command<TopicCategoryRequest> updateTopicCategory(Requesters requesters, TopicCreationLimitPolicy limits) {
        return editableTopicCommand("update-topic-category", TopicCategoryRequest.class, requesters, limits,
                TopicCategoryRequest::topicId,
                (body, requester) -> new TopicCommand.UpdateTopicCategoryCommand(
                        new TopicIdentifier(body.topicId()),
                        requester,
                        body.category(),
                        Instant.now()));
    }

    /** Images envoyées d'abord par {@code POST /api/media} (PNG/JPEG). */
    @Bean
    Command<TopicMediaRequest> updateTopicImage(Requesters requesters, TopicCreationLimitPolicy limits) {
        return editableTopicCommand("update-topic-image", TopicMediaRequest.class, requesters, limits,
                TopicMediaRequest::topicId,
                (body, requester) -> new TopicCommand.UpdateTopicImageCommand(
                        new TopicIdentifier(body.topicId()),
                        requester,
                        TopicAuthoringService.mediaUrl(body.url()),
                        Instant.now()));
    }

    @Bean
    Command<TopicMediaRequest> updateTopicBanner(Requesters requesters, TopicCreationLimitPolicy limits) {
        return editableTopicCommand("update-topic-banner", TopicMediaRequest.class, requesters, limits,
                TopicMediaRequest::topicId,
                (body, requester) -> new TopicCommand.UpdateTopicBannerCommand(
                        new TopicIdentifier(body.topicId()),
                        requester,
                        TopicAuthoringService.mediaUrl(body.url()),
                        Instant.now()));
    }

    @Bean
    Command<TopicMediaRequest> updateTopicPictogram(Requesters requesters, TopicCreationLimitPolicy limits) {
        return editableTopicCommand("update-topic-pictogram", TopicMediaRequest.class, requesters, limits,
                TopicMediaRequest::topicId,
                (body, requester) -> new TopicCommand.UpdateTopicPictogramCommand(
                        new TopicIdentifier(body.topicId()),
                        requester,
                        TopicAuthoringService.mediaUrl(body.url()),
                        Instant.now()));
    }

    @Bean
    Command<TopicTitlesRequest> updateTopicTitles(Requesters requesters, TopicCreationLimitPolicy limits) {
        return editableTopicCommand("update-topic-titles", TopicTitlesRequest.class, requesters, limits,
                TopicTitlesRequest::topicId,
                (body, requester) -> {
                    Map<TopicTitleTier, TopicTitle> titles = new EnumMap<>(TopicTitleTier.class);
                    body.titles().forEach((tier, title) -> {
                        if (title != null && !title.isBlank()) {
                            titles.put(tier, new TopicTitle(title));
                        }
                    });
                    return new TopicCommand.UpdateTopicTitlesCommand(
                            new TopicIdentifier(body.topicId()),
                            requester,
                            body.language(),
                            new TopicTierTitles(titles),
                            Instant.now());
                });
    }

    /** La limite de sujets publiés du plan gratuit est vérifiée avant l'envoi. */
    @Bean
    Command<TopicRequest> publishTopic(Requesters requesters, TopicCreationLimitPolicy limits) {
        return Command.preparedFor("publish-topic", TopicRequest.class, (caller, body) ->
                unlessStaff(caller, () -> limits.ensureCanPublish(body.topicId()))
                        .thenCompose(_ -> requesters.of(caller))
                        .thenApply(requester -> new TopicCommand.PublishTopicCommand(
                                new TopicIdentifier(body.topicId()),
                                requester,
                                Instant.now())));
    }

    @Bean
    Command<TopicRequest> unpublishTopic(Requesters requesters) {
        return requesterCommand("unpublish-topic", TopicRequest.class, requesters,
                (body, requester) -> new TopicCommand.UnpublishTopicCommand(
                        new TopicIdentifier(body.topicId()),
                        requester,
                        TopicUnpublishReason.AUTHOR_REQUEST,
                        Instant.now()));
    }

    @Bean
    Command<TopicRequest> deleteTopic(Requesters requesters) {
        return requesterCommand("delete-topic", TopicRequest.class, requesters,
                (body, requester) -> new TopicCommand.DeleteTopicCommand(
                        new TopicIdentifier(body.topicId()),
                        requester,
                        Instant.now()));
    }

    /** Le Premium du membre est préparé aussi : un administrateur doit l'avoir. */
    @Bean
    Command<TopicMemberRequest> addTopicMember(Requesters requesters, PremiumAccessPolicy premium) {
        return Command.preparedFor("add-topic-member", TopicMemberRequest.class, (caller, body) ->
                requesters.of(caller).thenCombine(premium.premium(body.userId()), (requester, memberPremium) ->
                        new TopicCommand.AddTopicMemberCommand(
                                new TopicIdentifier(body.topicId()),
                                requester,
                                new PlayerIdentifier(body.userId()),
                                body.role(),
                                memberPremium,
                                Instant.now())));
    }

    @Bean
    Command<TopicMemberRequest> updateTopicMemberRole(Requesters requesters,
                                                      PremiumAccessPolicy premium) {
        return Command.preparedFor("update-topic-member-role", TopicMemberRequest.class, (caller, body) ->
                requesters.of(caller).thenCombine(premium.premium(body.userId()), (requester, memberPremium) ->
                        new TopicCommand.UpdateTopicMemberRoleCommand(
                                new TopicIdentifier(body.topicId()),
                                requester,
                                new PlayerIdentifier(body.userId()),
                                body.role(),
                                memberPremium,
                                Instant.now())));
    }

    @Bean
    Command<RemoveTopicMemberRequest> removeTopicMember(Requesters requesters) {
        return requesterCommand("remove-topic-member", RemoveTopicMemberRequest.class, requesters,
                (body, requester) -> new TopicCommand.RemoveTopicMemberCommand(
                        new TopicIdentifier(body.topicId()),
                        requester,
                        new PlayerIdentifier(body.userId()),
                        Instant.now()));
    }

    /** Question en attente, dans les limites du plan ; un administrateur la crée en staff. L'id est renvoyé. */
    @Bean
    Command<CreateQuestionRequest> createQuestion(TopicAuthoringService authoring) {
        return Command.preparedFor("create-question", CreateQuestionRequest.class, authoring::createQuestion);
    }

    @Bean
    Command<QuestionContentUpdateRequest> updateQuestionContent(Requesters requesters,
                                                                TopicCreationLimitPolicy limits) {
        return editableQuestionCommand("update-question-content", QuestionContentUpdateRequest.class, requesters,
                limits, QuestionContentUpdateRequest::questionId,
                (body, requester) -> new QuestionCommand.UpdateQuestionContentCommand(
                        new QuestionIdentifier(body.questionId()),
                        requester,
                        TopicAuthoringService.content(body.content()),
                        Instant.now()));
    }

    @Bean
    Command<QuestionCorrectAnswerRequest> updateQuestionCorrectAnswer(Requesters requesters,
                                                                      TopicCreationLimitPolicy limits) {
        return editableQuestionCommand("update-question-correct-answer", QuestionCorrectAnswerRequest.class,
                requesters, limits, QuestionCorrectAnswerRequest::questionId,
                (body, requester) -> new QuestionCommand.UpdateQuestionCorrectAnswerCommand(
                        new QuestionIdentifier(body.questionId()),
                        requester,
                        body.correctAnswer(),
                        Instant.now()));
    }

    @Bean
    Command<QuestionImageRequest> updateQuestionImage(Requesters requesters, TopicCreationLimitPolicy limits) {
        return editableQuestionCommand("update-question-image", QuestionImageRequest.class, requesters, limits,
                QuestionImageRequest::questionId,
                (body, requester) -> new QuestionCommand.UpdateQuestionImageCommand(
                        new QuestionIdentifier(body.questionId()),
                        requester,
                        TopicAuthoringService.mediaUrl(body.imageUrl()),
                        Instant.now()));
    }

    @Bean
    Command<QuestionRequest> approveQuestion(Requesters requesters) {
        return requesterCommand("approve-question", QuestionRequest.class, requesters,
                (body, requester) -> new QuestionCommand.ApproveQuestionCommand(
                        new QuestionIdentifier(body.questionId()),
                        requester,
                        Instant.now()));
    }

    @Bean
    Command<RejectQuestionRequest> rejectQuestion(Requesters requesters) {
        return requesterCommand("reject-question", RejectQuestionRequest.class, requesters,
                (body, requester) -> new QuestionCommand.RejectQuestionCommand(
                        new QuestionIdentifier(body.questionId()),
                        requester,
                        new ModerationNote(body.reason()),
                        Instant.now()));
    }

    /** Une question qui revient en attente compte de nouveau dans la limite du sujet. */
    @Bean
    Command<QuestionRequest> resubmitQuestion(Requesters requesters, TopicCreationLimitPolicy limits) {
        return Command.preparedFor("resubmit-question", QuestionRequest.class, (caller, body) ->
                unlessStaff(caller, () -> limits.ensureQuestionCanReturn(body.questionId()))
                        .thenCompose(_ -> requesters.of(caller))
                        .thenApply(requester -> new QuestionCommand.ResubmitQuestionCommand(
                                new QuestionIdentifier(body.questionId()),
                                requester,
                                Instant.now())));
    }

    @Bean
    Command<QuestionRequest> reinstateQuestion(Requesters requesters) {
        return requesterCommand("reinstate-question", QuestionRequest.class, requesters,
                (body, requester) -> new QuestionCommand.ReinstateQuestionCommand(
                        new QuestionIdentifier(body.questionId()),
                        requester,
                        note(body.note()),
                        Instant.now()));
    }

    @Bean
    Command<QuestionRequest> archiveQuestion(Requesters requesters) {
        return requesterCommand("archive-question", QuestionRequest.class, requesters,
                (body, requester) -> new QuestionCommand.ArchiveQuestionCommand(
                        new QuestionIdentifier(body.questionId()),
                        requester,
                        note(body.note()),
                        Instant.now()));
    }

    @Bean
    Command<QuestionRequest> restoreQuestion(Requesters requesters, TopicCreationLimitPolicy limits) {
        return Command.preparedFor("restore-question", QuestionRequest.class, (caller, body) ->
                unlessStaff(caller, () -> limits.ensureQuestionCanReturn(body.questionId()))
                        .thenCompose(_ -> requesters.of(caller))
                        .thenApply(requester -> new QuestionCommand.RestoreQuestionCommand(
                                new QuestionIdentifier(body.questionId()),
                                requester,
                                note(body.note()),
                                Instant.now())));
    }

    @Bean
    Command<QuestionRequest> deleteQuestion(Requesters requesters) {
        return requesterCommand("delete-question", QuestionRequest.class, requesters,
                (body, requester) -> new QuestionCommand.DeleteQuestionCommand(
                        new QuestionIdentifier(body.questionId()),
                        requester,
                        Instant.now()));
    }

    /** Suivi d'un sujet par le joueur connecté (player). */
    @Bean
    Command<TopicRequest> followTopic() {
        return Command.of("follow-topic", TopicRequest.class,
                (user, body) -> FollowTopicCommand.of(
                        new com.joutio.player.domain.identifier.PlayerIdentifier(user),
                        new com.joutio.player.domain.identifier.TopicIdentifier(body.topicId()),
                        Instant.now()));
    }

    @Bean
    Command<TopicRequest> unfollowTopic() {
        return Command.of("unfollow-topic", TopicRequest.class,
                (user, body) -> UnfollowTopicCommand.of(
                        new com.joutio.player.domain.identifier.PlayerIdentifier(user),
                        new com.joutio.player.domain.identifier.TopicIdentifier(body.topicId()),
                        Instant.now()));
    }

    /** Depuis la revue d'une partie terminée : la question y a été jouée par le joueur. */
    @Bean
    Command<QuestionReportService.ReportQuestionRequest> reportQuestion(QuestionReportService reports) {
        return Command.prepared("report-question", QuestionReportService.ReportQuestionRequest.class, reports::report);
    }

    /** Un joueur signale un autre joueur, depuis sa fiche ou une partie qui les opposait. */
    @Bean
    Command<UserReportService.ReportPlayerRequest> reportPlayer(UserReportService reports) {
        return Command.prepared("report-player", UserReportService.ReportPlayerRequest.class, reports::report);
    }

    static @Nullable ModerationNote note(@Nullable String note) {
        if (note == null || note.isBlank()) {
            return null;
        }
        return new ModerationNote(note);
    }

    /** Les limites du plan gratuit ne s'appliquent pas au staff. */
    private static CompletableFuture<Void> unlessStaff(Caller caller, Supplier<CompletableFuture<Void>> limit) {
        if (caller.admin()) {
            return CompletableFuture.completedFuture(null);
        }
        return limit.get();
    }

    /** Une commande dont seul le {@link Requester} est préparé. */
    private static <B> Command<B> requesterCommand(String name,
                                                   Class<B> bodyType,
                                                   Requesters requesters,
                                                   BiFunction<B, Requester, Object> factory) {
        return Command.preparedFor(name, bodyType, (caller, body) ->
                requesters.of(caller).thenApply(requester -> factory.apply(body, requester)));
    }

    /** Une modification de sujet : un sujet publié gelé par la limite du plan gratuit ne s'édite plus. */
    private static <B> Command<B> editableTopicCommand(String name,
                                                       Class<B> bodyType,
                                                       Requesters requesters,
                                                       TopicCreationLimitPolicy limits,
                                                       Function<B, String> topicId,
                                                       BiFunction<B, Requester, Object> factory) {
        return Command.preparedFor(name, bodyType, (caller, body) ->
                unlessStaff(caller, () -> limits.ensureEditable(topicId.apply(body)))
                        .thenCompose(_ -> requesters.of(caller))
                        .thenApply(requester -> factory.apply(body, requester)));
    }

    /** Une modification de question : refusée si son sujet est gelé. */
    private static <B> Command<B> editableQuestionCommand(String name,
                                                          Class<B> bodyType,
                                                          Requesters requesters,
                                                          TopicCreationLimitPolicy limits,
                                                          Function<B, String> questionId,
                                                          BiFunction<B, Requester, Object> factory) {
        return Command.preparedFor(name, bodyType, (caller, body) ->
                unlessStaff(caller, () -> limits.ensureQuestionEditable(questionId.apply(body)))
                        .thenCompose(_ -> requesters.of(caller))
                        .thenApply(requester -> factory.apply(body, requester)));
    }
}
