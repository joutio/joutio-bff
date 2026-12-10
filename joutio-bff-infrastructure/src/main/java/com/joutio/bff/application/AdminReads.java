package com.joutio.bff.application;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.query.AdminUser;
import com.joutio.identity.domain.query.AdminUserDetail;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.identity.domain.query.UserReportQuery;
import com.joutio.identity.domain.query.UserReportStats;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.model.QuestionDifficulty;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.model.SearchText;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.QuestionQuery;
import com.joutio.theme.domain.query.QuestionReportQuery;
import com.joutio.theme.domain.query.QuestionReportStats;
import com.joutio.theme.domain.query.StaffQuestionDetail;
import com.joutio.theme.domain.query.StaffTopicOption;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Lectures de la console ({@code ROLE_ADMIN}, avenant du 2026-12-02 de l'ADR 0002) : non vivantes, chacune relaie
 * <b>une</b> requête de son service propriétaire, sans composition ; une liste traduit ses paramètres typés en
 * {@link SearchRequest}. Les pseudonymes et les noms de sujets sont composés par la console à partir des ids.
 */
@Service
public class AdminReads {

    /** Tri du catalogue des questions. */
    public enum QuestionSort {
        RECENT_UPDATED,
        RECENT_CREATED
    }

    /** Une file de signalements : les ouverts seulement, ou tout ce qui a été signalé. */
    public enum ReportQueue {
        OPEN,
        ALL
    }

    /** Tri d'une file de signalements. */
    public enum ReportSort {
        /** Le dernier signalement le plus récent d'abord. */
        RECENT_REPORT,
        /** Le plus de signalements ouverts d'abord. */
        MOST_REPORTS
    }

    private final QueryGateway queryGateway;

    public AdminReads(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    /** Le catalogue complet : {@code q} cherche dans les textes, sans accents ni casse. */
    public CompletableFuture<SearchResponse<EditorQuestion>> questions(@Nullable String query,
                                                                       @Nullable String topicId,
                                                                       @Nullable QuestionStatus status,
                                                                       @Nullable QuestionDifficulty difficulty,
                                                                       boolean reportedOnly,
                                                                       QuestionSort sort,
                                                                       int page,
                                                                       int size) {
        List<FilterRequest> filters = new ArrayList<>();
        if (query != null && !query.isBlank()) {
            filters.add(Searches.contains("searchText", SearchText.of(query).value()));
        }
        if (topicId != null) {
            filters.add(Searches.equalTo("topicId", topicId));
        }
        if (status != null) {
            filters.add(Searches.equalTo("status", status.name()));
        }
        if (difficulty != null) {
            filters.add(Searches.equalTo("difficulty", difficulty.name()));
        }
        if (reportedOnly) {
            filters.add(Searches.greaterThan("totalReports", 0));
        }
        SortRequest order = Searches.descending("updatedAt");
        if (sort == QuestionSort.RECENT_CREATED) {
            order = Searches.descending("createdAt");
        }
        return editorQuestions(Searches.of(filters, order, page, size));
    }

    /** La file des questions signalées, groupée par question. */
    public CompletableFuture<SearchResponse<EditorQuestion>> reportedQuestions(ReportQueue queue,
                                                                               @Nullable String topicId,
                                                                               @Nullable Boolean suspended,
                                                                               ReportSort sort,
                                                                               int page,
                                                                               int size) {
        List<FilterRequest> filters = new ArrayList<>();
        filters.add(reported(queue));
        if (topicId != null) {
            filters.add(Searches.equalTo("topicId", topicId));
        }
        if (Boolean.TRUE.equals(suspended)) {
            filters.add(Searches.equalTo("status", QuestionStatus.SUSPENDED.name()));
        }
        return editorQuestions(Searches.of(filters, reportOrder(sort), page, size));
    }

    public CompletableFuture<StaffQuestionDetail> question(String questionId) {
        return queryGateway.query(new QuestionQuery.GetStaffQuestionDetailQuery(new QuestionIdentifier(questionId)),
                QueryResponseTypes.instanceOf(StaffQuestionDetail.class));
    }

    public CompletableFuture<List<StaffTopicOption>> topicOptions() {
        return queryGateway.query(new TopicQuery.GetStaffTopicOptionsQuery(),
                QueryResponseTypes.multipleInstancesOf(StaffTopicOption.class));
    }

    public CompletableFuture<QuestionReportStats> questionReportStats() {
        return queryGateway.query(new QuestionReportQuery.GetQuestionReportStatsQuery(),
                QueryResponseTypes.instanceOf(QuestionReportStats.class));
    }

    /**
     * Le catalogue des comptes, les plus récents d'abord : {@code q} est un fragment d'e-mail (avec {@code @}) ou un
     * id exact ; {@code userIds} restreint aux comptes trouvés par pseudonyme (vide : aucun).
     */
    public CompletableFuture<SearchResponse<AdminUser>> users(@Nullable String query,
                                                              @Nullable List<String> userIds,
                                                              @Nullable AccountStatus status,
                                                              boolean reportedOnly,
                                                              int page,
                                                              int size) {
        List<FilterRequest> filters = new ArrayList<>();
        if (query != null && !query.isBlank()) {
            String trimmed = query.trim();
            if (trimmed.contains("@")) {
                filters.add(Searches.contains("email", trimmed.toLowerCase(Locale.ROOT)));
            } else {
                filters.add(Searches.equalTo("userId", trimmed));
            }
        }
        if (userIds != null) {
            if (userIds.isEmpty()) {
                return CompletableFuture.completedFuture(emptyUsers(page, size));
            }
            filters.add(Searches.in("userId", userIds));
        }
        if (status != null) {
            filters.add(Searches.equalTo("status", status.name()));
        }
        if (reportedOnly) {
            filters.add(Searches.greaterThan("totalReports", 0));
        }
        return adminUsers(Searches.of(filters, Searches.descending("createdAt"), page, size));
    }

    /** La file des joueurs signalés, groupée par joueur. */
    public CompletableFuture<SearchResponse<AdminUser>> reportedUsers(ReportQueue queue,
                                                                      @Nullable Boolean suspended,
                                                                      ReportSort sort,
                                                                      int page,
                                                                      int size) {
        List<FilterRequest> filters = new ArrayList<>();
        filters.add(reported(queue));
        if (Boolean.TRUE.equals(suspended)) {
            filters.add(Searches.equalTo("status", AccountStatus.SUSPENDED.name()));
        }
        return adminUsers(Searches.of(filters, reportOrder(sort), page, size));
    }

    public CompletableFuture<AdminUserDetail> user(String userId) {
        return queryGateway.query(new UserQuery.GetAdminUserDetailQuery(new UserIdentifier(userId)),
                QueryResponseTypes.instanceOf(AdminUserDetail.class));
    }

    public CompletableFuture<UserReportStats> userReportStats() {
        return queryGateway.query(new UserReportQuery.GetUserReportStatsQuery(),
                QueryResponseTypes.instanceOf(UserReportStats.class));
    }

    /** Recherche par pseudonyme chez player ; la console passe ensuite les ids au catalogue des comptes. */
    public CompletableFuture<List<PlayerProfile>> playerSuggestions(String query, int limit) {
        return queryGateway.query(new ProfileQuery.GetProfileSuggestionsQuery(query, limit),
                QueryResponseTypes.multipleInstancesOf(PlayerProfile.class));
    }

    private CompletableFuture<SearchResponse<EditorQuestion>> editorQuestions(SearchRequest request) {
        return queryGateway.query(new QuestionQuery.SearchEditorQuestionsQuery(request),
                QueryResponseTypes.searchResponseOf(EditorQuestion.class));
    }

    private CompletableFuture<SearchResponse<AdminUser>> adminUsers(SearchRequest request) {
        return queryGateway.query(new UserQuery.GetAdminUserPageQuery(request),
                QueryResponseTypes.searchResponseOf(AdminUser.class));
    }

    private static FilterRequest reported(ReportQueue queue) {
        if (queue == ReportQueue.OPEN) {
            return Searches.greaterThan("openReports", 0);
        }
        return Searches.greaterThan("totalReports", 0);
    }

    private static SortRequest reportOrder(ReportSort sort) {
        if (sort == ReportSort.MOST_REPORTS) {
            return Searches.descending("openReports");
        }
        return Searches.descending("lastReportedAt");
    }

    private static SearchResponse<AdminUser> emptyUsers(int page, int size) {
        return new SearchResponse<>(List.of(), page, size, 0, 0, List.of(), true, true, true);
    }
}
