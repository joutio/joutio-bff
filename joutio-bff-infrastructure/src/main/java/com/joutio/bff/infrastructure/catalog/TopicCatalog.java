package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.PremiumAccessPolicy;
import com.joutio.bff.application.TopicCreationLimitPolicy;
import com.joutio.bff.application.command.Caller;
import com.joutio.bff.application.command.Command;
import com.joutio.bff.application.query.Access;
import com.joutio.bff.application.query.Query;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.aggregate.TopicAggregate;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.model.FollowedTopicsEventResponse;
import com.joutio.theme.domain.model.FollowedTopicsResponse;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.QuestionPatch;
import com.joutio.theme.domain.model.QuestionReportsEventResponse;
import com.joutio.theme.domain.model.QuestionReportsResponse;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicPatch;
import com.joutio.theme.domain.model.TopicQueueResponse;
import com.joutio.theme.domain.model.TopicResponse;
import com.joutio.theme.domain.model.TopicStatsResponse;
import com.joutio.theme.domain.model.TopicTeamResponse;
import com.joutio.theme.domain.model.TopicTeamRole;
import com.joutio.theme.domain.model.TopicsByMemberEventResponse;
import com.joutio.theme.domain.model.TopicsByMemberResponse;
import com.joutio.theme.domain.query.QuestionReportQuery;
import com.joutio.theme.domain.query.TopicQuery;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;
import com.joutio.bff.application.QuestionReportService;
import com.joutio.bff.application.TopicAuthoringService;
import com.joutio.bff.application.UserReportService;
import com.joutio.bff.infrastructure.in.api.request.CreateQuestionRequest;
import com.joutio.bff.infrastructure.in.api.request.CreateTopicRequest;
import com.joutio.theme.domain.command.TopicFollowCommand;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Sujets et atelier (theme). Les droits sont vérifiés par les agrégats : chaque commande porte le {@link Requester}
 * du joueur, dont le Premium est préparé ici sans bloquer.
 */
@Configuration(proxyBeanMethods = false)
public class TopicCatalog {

    /** Corps d'une commande qui ne vise qu'un sujet. */
    public record TopicRequest(@NotBlank String topicId) {
    }

    /** Corps d'une commande qui ne vise qu'une question, avec une note ou un motif facultatifs. */
    public record QuestionRequest(@NotBlank String questionId, @Nullable String note) {
    }

    /** Modification d'un sujet : un champ absent reste inchangé (voir {@link TopicPatch}). */
    public record EditTopicRequest(
            @NotBlank String topicId,
            @Nullable Map<Language, String> names,
            @Nullable Map<Language, String> descriptions,
            @Nullable TopicCategory category,
            @Nullable String imageUrl,
            @Nullable String bannerUrl,
            @Nullable String pictogramUrl,
            @Nullable Map<Language, Map<String, String>> titles) {
    }

    public record TopicMemberRequest(@NotBlank String topicId, @NotBlank String userId, @NotNull TopicTeamRole role) {
    }

    public record RemoveTopicMemberRequest(@NotBlank String topicId, @NotBlank String userId) {
    }

    /** Modification d'une question : un champ absent reste inchangé (voir {@link QuestionPatch}). */
    public record EditQuestionRequest(
            @NotBlank String questionId,
            @Nullable Map<Language, QuestionPatch.Content> contents,
            @Nullable QuestionChoice correctAnswer,
            @Nullable String imageUrl) {
    }

    public record RejectQuestionRequest(@NotBlank String questionId, @NotNull String reason) {
    }

    /** Les sujets suivis du joueur (ids) : le client en tire le drapeau « suivi » des cartes. */
    @Bean
    Query<FollowedTopicsResponse, FollowedTopicsEventResponse> followedTopics() {
        return Query.events("followed-topics", TopicQuery.GetFollowedTopicsQuery::new, FollowedTopicsResponse.class,
                        FollowedTopicsResponse::version, FollowedTopicsEventResponse.class)
                .access(Access.SELF);
    }

    @Bean
    Query<TopicResponse, TopicResponse> topic() {
        return Query.of("topic", TopicQuery.GetTopicQuery::new, TopicResponse.class, TopicResponse::version)
                .access(Access.AUTHENTICATED);
    }

    @Bean
    Query<TopicStatsResponse, TopicStatsResponse> topicStats() {
        return Query.of("topic-stats", TopicQuery.GetTopicStatsQuery::new, TopicStatsResponse.class,
                        TopicStatsResponse::version)
                .access(Access.AUTHENTICATED);
    }

    /** L'équipe est publique, comme des crédits ; le client en tire les droits du lecteur. */
    @Bean
    Query<TopicTeamResponse, TopicTeamResponse> topicTeam() {
        return Query.of("topic-team", TopicQuery.GetTopicTeamQuery::new, TopicTeamResponse.class,
                        TopicTeamResponse::version)
                .access(Access.AUTHENTICATED);
    }

    @Bean
    Query<TopicQueueResponse, TopicQueueResponse> topicQueue() {
        return Query.of("topic-queue", TopicQuery.GetTopicQueueQuery::new, TopicQueueResponse.class,
                        TopicQueueResponse::version)
                .access(Access.AUTHENTICATED);
    }

    @Bean
    Query<TopicsByMemberResponse, TopicsByMemberEventResponse> topicsByMember() {
        return Query.events("topics-by-member", TopicQuery.GetTopicsByMemberQuery::new, TopicsByMemberResponse.class,
                        TopicsByMemberResponse::version, TopicsByMemberEventResponse.class)
                .access(Access.SELF);
    }

    /** Clé {@code lecteur:sujet} : theme refuse un lecteur qui n'est ni créateur ni administrateur du sujet. */
    @Bean
    Query<QuestionReportsResponse, QuestionReportsEventResponse> questionReports() {
        return Query.events("question-reports", QuestionReportQuery.GetQuestionReportsQuery::new,
                        QuestionReportsResponse.class, QuestionReportsResponse::version,
                        QuestionReportsEventResponse.class)
                .access(Access.VIEWER);
    }

    /** Un sujet publié gelé par la limite du plan gratuit ne s'édite plus. */
    @Bean
    Command<EditTopicRequest> editTopic(PremiumAccessPolicy premium, TopicCreationLimitPolicy limits) {
        return Command.preparedFor("edit-topic", EditTopicRequest.class, (caller, body) ->
                unlessStaff(caller, () -> limits.ensureEditable(body.topicId()))
                .thenCompose(_ -> requester(premium, caller))
                .thenApply(requester -> new TopicCommand.EditTopicCommand(body.topicId(), requester,
                        new TopicPatch(body.names(), body.descriptions(), body.category(), body.imageUrl(),
                                body.bannerUrl(), body.pictogramUrl(), body.titles()))));
    }

    /** La limite de sujets publiés du plan gratuit est vérifiée avant l'envoi. */
    @Bean
    Command<TopicRequest> publishTopic(PremiumAccessPolicy premium, TopicCreationLimitPolicy limits) {
        return Command.preparedFor("publish-topic", TopicRequest.class, (caller, body) ->
                unlessStaff(caller, () -> limits.ensureCanPublish(body.topicId()))
                        .thenCompose(_ -> requester(premium, caller))
                        .thenApply(requester -> new TopicCommand.PublishTopicCommand(body.topicId(), requester)));
    }

    @Bean
    Command<TopicRequest> unpublishTopic(PremiumAccessPolicy premium) {
        return topicCommand("unpublish-topic", premium, (body, requester) ->
                new TopicCommand.DraftTopicCommand(body.topicId(), requester, TopicAggregate.AUTHOR_REQUEST));
    }

    @Bean
    Command<TopicRequest> deleteTopic(PremiumAccessPolicy premium) {
        return topicCommand("delete-topic", premium, (body, requester) ->
                new TopicCommand.DeleteTopicCommand(body.topicId(), requester));
    }

    /** Le Premium du membre est préparé aussi : un administrateur doit l'avoir. */
    @Bean
    Command<TopicMemberRequest> setTopicMember(PremiumAccessPolicy premium) {
        return Command.preparedFor("set-topic-member", TopicMemberRequest.class, (caller, body) ->
                requester(premium, caller).thenCombine(premium.premium(body.userId()), (requester, memberPremium) ->
                        new TopicCommand.SetTopicMemberCommand(body.topicId(), requester, body.userId(), body.role(),
                                memberPremium)));
    }

    @Bean
    Command<RemoveTopicMemberRequest> removeTopicMember(PremiumAccessPolicy premium) {
        return Command.preparedFor("remove-topic-member", RemoveTopicMemberRequest.class, (caller, body) ->
                requester(premium, caller).thenApply(requester ->
                        new TopicCommand.RemoveTopicMemberCommand(body.topicId(), requester, body.userId())));
    }

    @Bean
    Command<EditQuestionRequest> editQuestion(PremiumAccessPolicy premium, TopicCreationLimitPolicy limits) {
        return Command.preparedFor("edit-question", EditQuestionRequest.class, (caller, body) ->
                unlessStaff(caller, () -> limits.ensureQuestionEditable(body.questionId()))
                        .thenCompose(_ -> requester(premium, caller))
                        .thenApply(requester -> new QuestionCommand.EditQuestionCommand(
                        body.questionId(), requester,
                        new QuestionPatch(body.contents(), body.correctAnswer(), body.imageUrl()))));
    }

    @Bean
    Command<QuestionRequest> approveQuestion(PremiumAccessPolicy premium) {
        return questionCommand("approve-question", premium, (body, requester) ->
                new QuestionCommand.ApproveQuestionCommand(body.questionId(), requester));
    }

    @Bean
    Command<RejectQuestionRequest> rejectQuestion(PremiumAccessPolicy premium) {
        return Command.preparedFor("reject-question", RejectQuestionRequest.class, (caller, body) ->
                requester(premium, caller).thenApply(requester ->
                        new QuestionCommand.RejectQuestionCommand(body.questionId(), requester, body.reason())));
    }

    /** Une question qui revient en attente compte de nouveau dans la limite du sujet. */
    @Bean
    Command<QuestionRequest> resubmitQuestion(PremiumAccessPolicy premium, TopicCreationLimitPolicy limits) {
        return Command.preparedFor("resubmit-question", QuestionRequest.class, (caller, body) ->
                unlessStaff(caller, () -> limits.ensureQuestionCanReturn(body.questionId()))
                        .thenCompose(_ -> requester(premium, caller))
                        .thenApply(requester -> new QuestionCommand.ResubmitQuestionCommand(body.questionId(),
                                requester)));
    }

    @Bean
    Command<QuestionRequest> reinstateQuestion(PremiumAccessPolicy premium) {
        return questionCommand("reinstate-question", premium, (body, requester) ->
                new QuestionCommand.ReinstateQuestionCommand(body.questionId(), requester, body.note()));
    }

    @Bean
    Command<QuestionRequest> archiveQuestion(PremiumAccessPolicy premium) {
        return questionCommand("archive-question", premium, (body, requester) ->
                new QuestionCommand.ArchiveQuestionCommand(body.questionId(), requester, body.note()));
    }

    @Bean
    Command<QuestionRequest> restoreQuestion(PremiumAccessPolicy premium, TopicCreationLimitPolicy limits) {
        return Command.preparedFor("restore-question", QuestionRequest.class, (caller, body) ->
                unlessStaff(caller, () -> limits.ensureQuestionCanReturn(body.questionId()))
                        .thenCompose(_ -> requester(premium, caller))
                        .thenApply(requester -> new QuestionCommand.RestoreQuestionCommand(body.questionId(),
                                requester, body.note())));
    }

    @Bean
    Command<QuestionRequest> deleteQuestion(PremiumAccessPolicy premium) {
        return questionCommand("delete-question", premium, (body, requester) ->
                new QuestionCommand.DeleteQuestionCommand(body.questionId(), requester));
    }

    /** Brouillon de sujet ; un administrateur crée un sujet « Officiel ». L'id du sujet est renvoyé. */
    @Bean
    Command<CreateTopicRequest> createTopic(TopicAuthoringService authoring) {
        return Command.preparedFor("create-topic", CreateTopicRequest.class, authoring::create);
    }

    /** Question en attente, dans les limites du plan ; un administrateur la crée en staff. L'id est renvoyé. */
    @Bean
    Command<CreateQuestionRequest> createQuestion(TopicAuthoringService authoring) {
        return Command.preparedFor("create-question", CreateQuestionRequest.class, authoring::createQuestion);
    }

    @Bean
    Command<TopicRequest> followTopic() {
        return Command.of("follow-topic", TopicRequest.class,
                (user, body) -> TopicFollowCommand.FollowTopicCommand.of(body.topicId(), user));
    }

    @Bean
    Command<TopicRequest> unfollowTopic() {
        return Command.of("unfollow-topic", TopicRequest.class,
                (user, body) -> TopicFollowCommand.UnfollowTopicCommand.of(body.topicId(), user));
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

    /**
     * Le joueur connecté, avec son Premium lu sans bloquer ; un administrateur ({@code ROLE_ADMIN}) agit en staff
     * (avenant du 2026-12-02 de l'ADR 0002).
     */
    static CompletableFuture<Requester> requester(PremiumAccessPolicy premium, Caller caller) {
        if (caller.admin()) {
            return CompletableFuture.completedFuture(Requester.staff(caller.userId()));
        }
        return premium.premium(caller.userId()).thenApply(isPremium -> Requester.player(caller.userId(), isPremium));
    }

    /** Les limites du plan gratuit ne s'appliquent pas au staff. */
    private static CompletableFuture<Void> unlessStaff(Caller caller, Supplier<CompletableFuture<Void>> limit) {
        return caller.admin() ? CompletableFuture.completedFuture(null) : limit.get();
    }

    private static Command<TopicRequest> topicCommand(
            String name, PremiumAccessPolicy premium,
            java.util.function.BiFunction<TopicRequest, Requester, Object> factory) {
        return Command.preparedFor(name, TopicRequest.class, (caller, body) ->
                requester(premium, caller).thenApply(requester -> factory.apply(body, requester)));
    }

    private static Command<QuestionRequest> questionCommand(
            String name, PremiumAccessPolicy premium,
            java.util.function.BiFunction<QuestionRequest, Requester, Object> factory) {
        return Command.preparedFor(name, QuestionRequest.class, (caller, body) ->
                requester(premium, caller).thenApply(requester -> factory.apply(body, requester)));
    }
}
