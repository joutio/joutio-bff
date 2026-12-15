package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.domain.query.LeaderboardBoard;
import com.joutio.bff.domain.model.LeaderboardScope;
import com.joutio.bff.application.service.leaderboard.LeaderboardScopeService;
import com.joutio.bff.domain.model.ReportLocation;
import com.joutio.bff.application.service.topic.Requesters;
import com.joutio.bff.application.query.Searches;
import com.joutio.bff.domain.query.Suggestions;
import com.joutio.bff.domain.query.TopicFacets;
import com.joutio.bff.domain.exception.BffError;
import com.joutio.bff.application.query.Read;
import com.joutio.leaderboard.domain.model.LeaderboardPeriod;
import com.joutio.leaderboard.domain.query.LeaderboardEntry;
import com.joutio.leaderboard.domain.query.LeaderboardQuery;
import com.joutio.leaderboard.domain.query.LeaderboardRank;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerTopicFollow;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.player.domain.query.RelationQuery;
import com.joutio.theme.domain.exception.QuestionReportProblems;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionReportIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.SearchText;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.QuestionQuery;
import com.joutio.theme.domain.query.QuestionReport;
import com.joutio.theme.domain.query.QuestionReportQuery;
import com.joutio.theme.domain.query.ReportedQuestion;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicCard;
import com.joutio.theme.domain.query.TopicFacetCount;
import com.joutio.theme.domain.query.TopicQuery;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Les lectures ponctuelles des sujets : catalogue publié, listes du joueur, classement, atelier et recherche globale.
 * La fiche se compose côté client (ressources {@code topic}, {@code topic-popularity}, {@code topic-follow},
 * {@code topic-progress}, rang, complétion) ; une liste se lit une fois, chaque élément se suit par sa requête.
 */
@Configuration(proxyBeanMethods = false)
public class TopicReadCatalog {

    /** Tri du catalogue. */
    public enum TopicSort {
        /** Les plus suivis. */
        POPULAR,
        /** Les plus joués. */
        MOST_PLAYED,
        /** Par nom. */
        ALPHA,
        /** Les plus frais (publication, questions approuvées). */
        RECENT,
        /** Parties créées sur 24 h, puis toutes les parties, puis le nom (« En ce moment »). */
        TRENDING
    }

    /** Horizon d'un classement. */
    public enum LeaderboardHorizon {
        ALL_TIME,
        MONTHLY
    }

    public record TopicsParams(@Nullable String q,
                               @Nullable TopicCategory category,
                               @Nullable Boolean followed,
                               @Nullable TopicSort sort,
                               @Nullable @Min(0) Integer page,
                               @Nullable @Min(1) @Max(100) Integer size) {

        public TopicsParams {
            followed = Objects.requireNonNullElse(followed, false);
            sort = Objects.requireNonNullElse(sort, TopicSort.POPULAR);
            page = Objects.requireNonNullElse(page, 0);
            size = Objects.requireNonNullElse(size, 24);
        }
    }

    /** 1 à 3 centres d'intérêt, dans l'ordre ; {@code exclude} : les sujets déjà suivis (200 au plus). */
    public record RecommendedParams(@NotNull List<TopicCategory> interests,
                                    @Nullable @Size(max = 200) List<String> exclude,
                                    @Nullable @Min(1) @Max(10) Integer perCategory) {

        public RecommendedParams {
            exclude = Objects.requireNonNullElse(exclude, List.of());
            perCategory = Objects.requireNonNullElse(perCategory, 3);
        }
    }

    public record FacetsParams(@Nullable String q, @Nullable Boolean followed) {

        public FacetsParams {
            followed = Objects.requireNonNullElse(followed, false);
        }
    }

    public record TopicParams(@NotBlank String topicId) {
    }

    /** {@code month} ({@code AAAA-MM}) : le mois d'un classement mensuel, le mois courant (UTC) s'il est absent. */
    public record LeaderboardParams(@NotBlank String topicId,
                                    @Nullable LeaderboardHorizon period,
                                    @Nullable @Pattern(regexp = "\\d{4}-(0[1-9]|1[0-2])") String month,
                                    @Nullable LeaderboardScope scope,
                                    @Nullable @Min(0) Integer page,
                                    @Nullable @Min(1) @Max(100) Integer size) {

        public LeaderboardParams {
            period = Objects.requireNonNullElse(period, LeaderboardHorizon.ALL_TIME);
            scope = Objects.requireNonNullElse(scope, LeaderboardScope.WORLD);
            page = Objects.requireNonNullElse(page, 0);
            size = Objects.requireNonNullElse(size, 25);
        }
    }

    public record ReportParams(@NotBlank String reportId) {
    }

    public record SuggestionsParams(@NotBlank String q, @Nullable @Min(1) @Max(20) Integer limit) {

        public SuggestionsParams {
            limit = Objects.requireNonNullElse(limit, 8);
        }
    }

    /** Une page du catalogue publié ; {@code TRENDING} se rabat sur les plus joués parmi les sujets suivis. */
    @Bean
    Read<TopicsParams> topics(QueryGateway queryGateway) {
        return Read.page("topics", TopicsParams.class, TopicCard.class)
                .prepared((user, params) -> {
                    if (params.sort() == TopicSort.TRENDING && !params.followed()) {
                        return trending(queryGateway, params.page(), params.size());
                    }
                    return published(queryGateway, user, params.q(), params.category(), params.followed())
                            .thenCompose(filters -> {
                                if (filters.isEmpty()) {
                                    return CompletableFuture.completedFuture(empty(params.page(), params.size()));
                                }
                                SearchRequest request = Searches.of(
                                        filters.get(),
                                        order(params.sort()),
                                        params.page(),
                                        params.size());
                                return queryGateway.query(
                                        new TopicQuery.SearchTopicCardsQuery(request),
                                        QueryResponseTypes.searchResponseOf(TopicCard.class));
                            });
                });
    }

    /** « Pour toi » : pour chaque centre d'intérêt, ses sujets publiés les plus suivis, hors exclus. */
    @Bean
    Read<RecommendedParams> recommendedTopics() {
        return Read.list("recommended-topics", RecommendedParams.class, TopicCard.class)
                .query((_, params) -> {
                    List<TopicCategory> interests = params.interests();
                    if (interests.isEmpty() || interests.size() > 3 || Set.copyOf(interests).size() != interests.size()) {
                        throw BffError.INVALID_INTERESTS.problem("One to three distinct interests are required");
                    }
                    return new TopicQuery.GetRecommendedTopicsQuery(
                            interests,
                            params.exclude().stream().map(TopicIdentifier::new).toList(),
                            params.perCategory());
                });
    }

    /** Facettes du catalogue, éventuellement restreintes aux sujets suivis. */
    @Bean
    Read<FacetsParams> topicFacets(QueryGateway queryGateway) {
        return Read.one("topic-facets", FacetsParams.class, TopicFacets.class)
                .prepared((user, params) -> published(queryGateway, user, params.q(), null, params.followed())
                        .thenCompose(filters -> {
                            if (filters.isEmpty()) {
                                return CompletableFuture.completedFuture(facets(List.of()));
                            }
                            SearchRequest request = Searches.of(filters.get(), order(TopicSort.POPULAR), 0, 1);
                            return queryGateway.query(
                                            new TopicQuery.GetTopicFacetsQuery(request),
                                            QueryResponseTypes.multipleInstancesOf(TopicFacetCount.class))
                                    .thenApply(TopicReadCatalog::facets);
                        }));
    }

    /** Les suivis en cours du joueur connecté ; chacun se suit par {@code topic-follow}. */
    @Bean
    Read<Read.NoParams> followedTopics() {
        return Read.list("followed-topics", Read.NoParams.class, PlayerTopicFollow.class)
                .query((user, _) -> new RelationQuery.GetFollowedTopicsQuery(
                        new com.joutio.player.domain.identifier.PlayerIdentifier(user)));
    }

    /** « Mes sujets » : ceux dont le joueur est membre, brouillons compris ; chacun se suit par {@code topic}. */
    @Bean
    Read<Read.NoParams> myTopics() {
        return Read.list("my-topics", Read.NoParams.class, Topic.class)
                .query((user, _) -> new TopicQuery.GetTopicsByMemberQuery(new PlayerIdentifier(user)));
    }

    /** Rang du joueur connecté dans le classement depuis toujours ; rien s'il n'y figure pas. */
    @Bean
    Read<TopicParams> topicRank(QueryGateway queryGateway) {
        return Read.one("topic-rank", TopicParams.class, LeaderboardRank.class)
                .prepared((user, params) -> rank(
                        queryGateway,
                        params.topicId(),
                        user,
                        LeaderboardPeriod.allTime(),
                        com.joutio.leaderboard.domain.model.LeaderboardScope.world())
                        .thenApply(rank -> rank.orElse(null)));
    }

    /** Une page du classement et le rang du joueur connecté, dans la portée demandée. */
    @Bean
    Read<LeaderboardParams> topicLeaderboard(QueryGateway queryGateway, LeaderboardScopeService scopes) {
        return Read.one("topic-leaderboard", LeaderboardParams.class, LeaderboardBoard.class)
                .prepared((user, params) -> scopes.resolve(params.scope(), user).thenCompose(scope -> {
                    LeaderboardPeriod period = period(params);
                    CompletableFuture<SearchResponse<LeaderboardEntry>> page = queryGateway.query(
                            new LeaderboardQuery.GetTopicLeaderboardQuery(
                                    new com.joutio.leaderboard.domain.identifier.TopicIdentifier(params.topicId()),
                                    period,
                                    scope,
                                    params.page(),
                                    params.size()),
                            QueryResponseTypes.searchResponseOf(LeaderboardEntry.class));
                    CompletableFuture<Optional<LeaderboardRank>> me =
                            rank(queryGateway, params.topicId(), user, period, scope);
                    return page.thenCombine(me, (entries, rank) -> new LeaderboardBoard(entries, rank.orElse(null)));
                }));
    }

    /** Les questions signalées d'un sujet, pour son équipe de gestion (theme refuse les autres). */
    @Bean
    Read<TopicParams> reportedQuestions() {
        return Read.list("reported-questions", TopicParams.class, ReportedQuestion.class)
                .query((user, params) -> new QuestionReportQuery.GetReportedQuestionsQuery(
                        new PlayerIdentifier(user),
                        new TopicIdentifier(params.topicId())));
    }

    /** Les questions de l'atelier : toutes pour un gestionnaire, les siennes pour un rédacteur (theme). */
    @Bean
    Read<TopicParams> editorQuestions(QueryGateway queryGateway, Requesters requesters) {
        return Read.list("editor-questions", TopicParams.class, EditorQuestion.class)
                .prepared((user, params) -> requesters.player(user).thenCompose(requester -> queryGateway.query(
                        new QuestionQuery.GetEditorQuestionsQuery(new TopicIdentifier(params.topicId()), requester),
                        QueryResponseTypes.multipleInstancesOf(EditorQuestion.class))));
    }

    /** Où se trouve un signalement (lien d'une notification). */
    @Bean
    Read<ReportParams> questionReportLocation(QueryGateway queryGateway) {
        return Read.one("question-report-location", ReportParams.class, ReportLocation.class)
                .prepared((_, params) -> queryGateway.query(
                                new QuestionReportQuery.GetQuestionReportQuery(
                                        new QuestionReportIdentifier(params.reportId())),
                                QueryResponseTypes.instanceOf(QuestionReport.class))
                        .thenApply(report -> {
                            if (report == null) {
                                throw new QuestionReportProblems.QuestionReportNotFoundProblem(params.reportId());
                            }
                            return new ReportLocation(report.topicId().value(), report.questionId().value());
                        }));
    }

    /** Recherche globale (palette ⌘K) : sujets les plus suivis et joueurs dont le pseudonyme correspond. */
    @Bean
    Read<SuggestionsParams> suggestions(QueryGateway queryGateway) {
        return Read.one("suggestions", SuggestionsParams.class, Suggestions.class)
                .prepared((_, params) -> {
                    SearchRequest request = Searches.of(
                            List.of(
                                    Searches.equalTo("status", TopicStatus.PUBLISHED.name()),
                                    Searches.contains("searchText", SearchText.of(params.q()).value())),
                            Searches.descending("followers"),
                            0,
                            params.limit());
                    CompletableFuture<List<String>> topics = queryGateway.query(
                                    new TopicQuery.SearchTopicCardsQuery(request),
                                    QueryResponseTypes.searchResponseOf(TopicCard.class))
                            .thenApply(page -> page.content().stream().map(card -> card.topicId().value()).toList());
                    CompletableFuture<List<String>> players = queryGateway.query(
                                    new ProfileQuery.GetProfileSuggestionsQuery(params.q(), params.limit()),
                                    QueryResponseTypes.multipleInstancesOf(PlayerProfile.class))
                            .thenApply(profiles -> profiles.stream()
                                    .map(profile -> profile.playerId().value())
                                    .toList());
                    return topics.thenCombine(players, Suggestions::new);
                });
    }

    /** Les filtres du catalogue publié ; vide quand le lecteur ne veut que ses suivis et n'en a aucun. */
    private static CompletableFuture<Optional<List<FilterRequest>>> published(QueryGateway queryGateway,
                                                                              String viewerId,
                                                                              @Nullable String query,
                                                                              @Nullable TopicCategory category,
                                                                              boolean followedOnly) {
        List<FilterRequest> filters = new ArrayList<>();
        filters.add(Searches.equalTo("status", TopicStatus.PUBLISHED.name()));
        if (query != null && !query.isBlank()) {
            filters.add(Searches.contains("searchText", SearchText.of(query).value()));
        }
        if (category != null) {
            filters.add(Searches.equalTo("category", category.name()));
        }
        if (!followedOnly) {
            return CompletableFuture.completedFuture(Optional.of(filters));
        }
        RelationQuery.GetFollowedTopicsQuery followed = new RelationQuery.GetFollowedTopicsQuery(
                new com.joutio.player.domain.identifier.PlayerIdentifier(viewerId));
        return queryGateway.query(followed, QueryResponseTypes.multipleInstancesOf(PlayerTopicFollow.class))
                .thenApply(follows -> {
                    if (follows.isEmpty()) {
                        return Optional.empty();
                    }
                    List<String> topicIds = follows.stream().map(follow -> follow.topicId().value()).toList();
                    filters.add(Searches.in("topicId", topicIds));
                    return Optional.of(filters);
                });
    }

    private static CompletableFuture<SearchResponse<TopicCard>> trending(QueryGateway queryGateway, int page, int size) {
        if (page > 0) {
            return CompletableFuture.completedFuture(empty(page, size));
        }
        return queryGateway.query(
                        new TopicQuery.GetTrendingTopicCardsQuery(size),
                        QueryResponseTypes.multipleInstancesOf(TopicCard.class))
                .thenApply(cards -> new SearchResponse<>(
                        cards,
                        0,
                        size,
                        cards.size(),
                        1,
                        List.of(),
                        true,
                        true,
                        cards.isEmpty()));
    }

    private static SortRequest order(TopicSort sort) {
        return switch (sort) {
            case POPULAR -> Searches.descending("followers");
            case MOST_PLAYED, TRENDING -> Searches.descending("games");
            case ALPHA -> Searches.ascending("nameFr");
            case RECENT -> Searches.descending("freshAt");
        };
    }

    private static SearchResponse<TopicCard> empty(int page, int size) {
        return new SearchResponse<>(List.of(), page, size, 0, 0, List.of(), true, true, true);
    }

    private static TopicFacets facets(List<TopicFacetCount> counts) {
        Map<TopicCategory, Long> byCategory = new EnumMap<>(TopicCategory.class);
        for (TopicFacetCount count : counts) {
            byCategory.merge(count.category(), count.count(), Long::sum);
        }
        long total = byCategory.values().stream().mapToLong(Long::longValue).sum();
        List<TopicFacets.CategoryFacet> categories = List.of(TopicCategory.values())
                .stream()
                .map(category -> new TopicFacets.CategoryFacet(
                        category.name(),
                        category.label(),
                        byCategory.getOrDefault(category, 0L)))
                .toList();
        return new TopicFacets(total, categories);
    }

    private static CompletableFuture<Optional<LeaderboardRank>> rank(
            QueryGateway queryGateway,
            String topicId,
            String playerId,
            LeaderboardPeriod period,
            com.joutio.leaderboard.domain.model.LeaderboardScope scope) {
        LeaderboardQuery.GetTopicRankQuery query = new LeaderboardQuery.GetTopicRankQuery(
                new com.joutio.leaderboard.domain.identifier.TopicIdentifier(topicId),
                new com.joutio.leaderboard.domain.identifier.PlayerIdentifier(playerId),
                period,
                scope);
        return queryGateway.query(query, QueryResponseTypes.optionalInstanceOf(LeaderboardRank.class));
    }

    private static LeaderboardPeriod period(LeaderboardParams params) {
        if (params.period() == LeaderboardHorizon.ALL_TIME) {
            return LeaderboardPeriod.allTime();
        }
        if (params.month() == null) {
            return LeaderboardPeriod.monthOf(Instant.now());
        }
        return LeaderboardPeriod.of(YearMonth.parse(params.month()));
    }
}
