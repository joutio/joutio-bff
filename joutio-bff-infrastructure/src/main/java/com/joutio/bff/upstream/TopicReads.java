package com.joutio.bff.upstream;

import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.theme.domain.exception.TopicProblems;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.query.CreationQuota;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.QuestionQuery;
import com.joutio.theme.domain.query.QuestionReport;
import com.joutio.theme.domain.query.QuestionReportQuery;
import com.joutio.theme.domain.query.QuestionReportStats;
import com.joutio.theme.domain.query.QuestionReportThread;
import com.joutio.theme.domain.query.ReportedQuestion;
import com.joutio.theme.domain.query.StaffQuestionDetail;
import com.joutio.theme.domain.query.StaffTopicOption;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicCard;
import com.joutio.theme.domain.query.TopicFacetCount;
import com.joutio.theme.domain.query.TopicPopularity;
import com.joutio.theme.domain.query.TopicQuery;
import com.joutio.theme.domain.query.WorkshopQuestion;
import com.joutio.theme.domain.query.WorkshopTopic;
import org.axonframework.queryhandling.QueryGateway;
import org.axonframework.queryhandling.SubscriptionQueryResult;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Cartes et facettes des sujets, telles que theme les sert. */
@Component
public class TopicReads {

    private final QueryGateway queries;
    private final Duration projectionGrace;

    public TopicReads(QueryGateway queries, @Value("${joutio.projection-grace:5s}") Duration projectionGrace) {
        this.queries = queries;
        this.projectionGrace = projectionGrace;
    }

    /** Le sujet tel que theme le tient (équipe, fermeture comprises), {@code null} s'il n'existe pas. */
    public CompletableFuture<@Nullable Topic> topic(String topicId) {
        return queries.query(new TopicQuery.GetTopicQuery(new TopicIdentifier(topicId)),
                QueryResponseTypes.instanceOf(Topic.class));
    }

    /** Les compteurs du sujet (abonnés, parties, questions approuvées), {@code null} avant tout compte. */
    public CompletableFuture<@Nullable TopicPopularity> popularity(String topicId) {
        return queries.query(new TopicQuery.GetTopicPopularityQuery(new TopicIdentifier(topicId)),
                QueryResponseTypes.instanceOf(TopicPopularity.class));
    }

    /** « En ce moment » : les {@code limit} sujets publiés les plus joués récemment. */
    public CompletableFuture<List<TopicCard>> trending(int limit) {
        return queries.query(new TopicQuery.GetTrendingTopicCardsQuery(limit),
                QueryResponseTypes.multipleInstancesOf(TopicCard.class));
    }

    /** Une page de cartes, filtrée et triée par {@code request}. */
    public CompletableFuture<SearchResponse<TopicCard>> cards(SearchRequest request) {
        return queries.query(new TopicQuery.SearchTopicCardsQuery(request),
                QueryResponseTypes.searchResponseOf(TopicCard.class));
    }

    /**
     * Les cartes de ces sujets, en une requête, quel que soit leur statut, dans un ordre quelconque ; un sujet inconnu
     * est absent. Les identifiants viennent d'un autre service : ils passent par leur valeur.
     */
    public CompletableFuture<List<TopicCard>> cardsByIds(Collection<String> topicIds) {
        List<String> ids = topicIds.stream().distinct().toList();
        if (ids.isEmpty()) {
            return CompletableFuture.completedFuture(List.of());
        }
        SearchRequest request = SearchRules.of(
                List.of(SearchRules.in("topicId", ids)),
                SearchRules.ascending("topicId"),
                0,
                ids.size());
        return cards(request).thenApply(SearchResponse::content);
    }

    /** La carte de ce sujet, quel que soit son statut ; un sujet inconnu est refusé ({@code urn:joutio:topic:notFound}). */
    public CompletableFuture<TopicCard> card(String topicId) {
        return cardsByIds(List.of(topicId)).thenApply(cards -> cards.stream().findFirst()
                .orElseThrow(() -> new TopicProblems.TopicNotFoundProblem(topicId)));
    }

    /** Les sujets par univers, avec les filtres de {@code request}. */
    public CompletableFuture<List<TopicFacetCount>> facets(SearchRequest request) {
        return queries.query(new TopicQuery.GetTopicFacetsQuery(request),
                QueryResponseTypes.multipleInstancesOf(TopicFacetCount.class));
    }

    // ============================== Atelier ==============================

    /** Une page de « Mes sujets » du lecteur, vus par lui (droits, gel, modération). */
    public CompletableFuture<SearchResponse<WorkshopTopic>> workshopTopics(UserIdentifier viewerId,
                                                                           SearchRequest request) {
        return queries.query(new TopicQuery.SearchWorkshopTopicsQuery(playerOf(viewerId), request),
                QueryResponseTypes.searchResponseOf(WorkshopTopic.class));
    }

    /** Les sujets que le lecteur modère et qui l'attendent. */
    public CompletableFuture<List<WorkshopTopic>> workshopTodo(UserIdentifier viewerId) {
        return queries.query(new TopicQuery.GetWorkshopTodoQuery(playerOf(viewerId)),
                QueryResponseTypes.multipleInstancesOf(WorkshopTopic.class));
    }

    /** Un sujet de l'atelier vu par le lecteur ; refusé hors de l'équipe ({@code urn:joutio:topic:notOwner}). */
    public CompletableFuture<WorkshopTopic> workshopTopic(String topicId, UserIdentifier viewerId) {
        return queries.query(new TopicQuery.GetTopicWorkshopQuery(new TopicIdentifier(topicId), playerOf(viewerId)),
                QueryResponseTypes.instanceOf(WorkshopTopic.class));
    }

    /** Les plafonds de création du joueur et où il en est. */
    public CompletableFuture<CreationQuota> creationQuota(UserIdentifier playerId) {
        return queries.query(new TopicQuery.GetCreationQuotaQuery(playerOf(playerId)),
                QueryResponseTypes.instanceOf(CreationQuota.class));
    }

    /** Le sujet publié qui porte déjà ce nom, sans accents ni casse ; {@code null} s'il n'y en a pas. */
    public CompletableFuture<@Nullable TopicCard> publishedTopicNamed(String name) {
        return queries.query(new TopicQuery.FindPublishedTopicByNameQuery(name),
                QueryResponseTypes.instanceOf(TopicCard.class));
    }

    /** Une page des questions de l'atelier que le lecteur voit, avec ce qu'il peut en faire. */
    public CompletableFuture<SearchResponse<WorkshopQuestion>> editorQuestions(String topicId, UserIdentifier viewerId,
                                                                               SearchRequest request) {
        return queries.query(new QuestionQuery.GetEditorQuestionsQuery(new TopicIdentifier(topicId),
                        playerOf(viewerId), request),
                QueryResponseTypes.searchResponseOf(WorkshopQuestion.class));
    }

    /** Une question de l'atelier vue par le lecteur. */
    public CompletableFuture<WorkshopQuestion> editorQuestion(String questionId, UserIdentifier viewerId) {
        return queries.query(new QuestionQuery.GetEditorQuestionQuery(new QuestionIdentifier(questionId),
                        playerOf(viewerId)),
                QueryResponseTypes.instanceOf(WorkshopQuestion.class));
    }

    /** Les questions du sujet avec un signalement ouvert, la plus récemment signalée d'abord (100 au plus). */
    public CompletableFuture<List<ReportedQuestion>> reportedQuestions(String topicId, UserIdentifier viewerId) {
        return queries.query(new QuestionReportQuery.GetReportedQuestionsQuery(playerOf(viewerId),
                        new TopicIdentifier(topicId)),
                QueryResponseTypes.multipleInstancesOf(ReportedQuestion.class));
    }

    /** Le fil des signalements d'une question, {@code null} sans signalement. */
    public CompletableFuture<@Nullable QuestionReportThread> reportThread(String questionId, UserIdentifier viewerId) {
        return queries.query(new QuestionReportQuery.GetQuestionReportThreadQuery(playerOf(viewerId),
                        new QuestionIdentifier(questionId)),
                QueryResponseTypes.instanceOf(QuestionReportThread.class));
    }

    /** Un signalement de question, {@code null} s'il n'existe pas. */
    public CompletableFuture<@Nullable QuestionReport> questionReport(String reportId) {
        return queries.query(new QuestionReportQuery.GetQuestionReportQuery(new QuestionReportIdentifier(reportId)),
                QueryResponseTypes.instanceOf(QuestionReport.class));
    }

    // ============================== Console ==============================

    /** Une page du catalogue complet des questions, vues par le staff. */
    public CompletableFuture<SearchResponse<EditorQuestion>> staffQuestions(SearchRequest request) {
        return queries.query(new QuestionQuery.SearchEditorQuestionsQuery(request),
                QueryResponseTypes.searchResponseOf(EditorQuestion.class));
    }

    /** Une question et tous ses signalements, signalants compris. */
    public CompletableFuture<StaffQuestionDetail> staffQuestion(String questionId) {
        return queries.query(new QuestionQuery.GetStaffQuestionDetailQuery(new QuestionIdentifier(questionId)),
                QueryResponseTypes.instanceOf(StaffQuestionDetail.class));
    }

    /** Tous les sujets, brouillons compris, pour les filtres et la création de la console. */
    public CompletableFuture<List<StaffTopicOption>> staffTopics() {
        return queries.query(new TopicQuery.GetStaffTopicOptionsQuery(),
                QueryResponseTypes.multipleInstancesOf(StaffTopicOption.class));
    }

    /** Les compteurs de la modération des questions. */
    public CompletableFuture<QuestionReportStats> questionReportStats() {
        return queries.query(new QuestionReportQuery.GetQuestionReportStatsQuery(),
                QueryResponseTypes.instanceOf(QuestionReportStats.class));
    }

    /**
     * Chaque sujet de l'atelier du joueur qui change (le sujet, son équipe, ses questions, ses signalements), à partir
     * de maintenant : la lecture « Mes sujets » en abonnement, sur sa plus petite page.
     */
    public Flux<TopicIdentifier> watchWorkshop(UserIdentifier playerId) {
        SearchRequest smallest = SearchRules.of(List.of(), SearchRules.descending("updatedAt"), 0, 1);
        return SubscriptionQueries.updates(queries, new TopicQuery.SearchWorkshopTopicsQuery(playerOf(playerId), smallest),
                QueryResponseTypes.searchResponseOf(WorkshopTopic.class),
                QueryResponseTypes.instanceOf(TopicIdentifier.class));
    }

    /**
     * L'attente du sujet que le joueur va créer, dans son atelier : Mon sujet, lu dès la réponse de la création, le
     * trouve. La lecture « Mes sujets » en abonnement, sur sa plus petite page (le plus récent d'abord), voit le sujet
     * dans sa valeur initiale s'il est déjà projeté, sinon dans la mise à jour que theme pousse à l'équipe.
     */
    public ProjectionWatch createdWorkshopTopic(UserIdentifier creatorId, TopicIdentifier topicId) {
        SearchRequest newest = SearchRules.of(List.of(), SearchRules.descending("updatedAt"), 0, 1);
        SubscriptionQueryResult<SearchResponse<WorkshopTopic>, TopicIdentifier> result = queries.subscriptionQuery(
                new TopicQuery.SearchWorkshopTopicsQuery(playerOf(creatorId), newest),
                QueryResponseTypes.searchResponseOf(WorkshopTopic.class),
                QueryResponseTypes.instanceOf(TopicIdentifier.class));
        Mono<Void> projected = result.initialResult()
                .filter(page -> page.content().stream().anyMatch(item -> item.topic().topicId().equals(topicId)))
                .map(_ -> topicId)
                .switchIfEmpty(result.updates().filter(topicId::equals).next())
                .timeout(projectionGrace, Mono.empty())
                .then();
        return new ProjectionWatch(result, projected);
    }

    private static PlayerIdentifier playerOf(UserIdentifier userId) {
        return new PlayerIdentifier(userId.value());
    }
}
