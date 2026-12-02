package com.joutio.bff.application;

import com.joutio.identity.domain.model.AdminUserDetailResponse;
import com.joutio.identity.domain.model.AdminUserFilter;
import com.joutio.identity.domain.model.AdminUserPage;
import com.joutio.identity.domain.model.UserReportSort;
import com.joutio.identity.domain.model.UserReportStats;
import com.joutio.identity.domain.model.UserReportSummaryFilter;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.identity.domain.query.UserReportQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.model.ProfileResponse;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.theme.domain.model.AdminQuestionDetailResponse;
import com.joutio.theme.domain.model.AdminTopicOptionResponse;
import com.joutio.theme.domain.model.QuestionAdminFilter;
import com.joutio.theme.domain.model.QuestionAdminSort;
import com.joutio.theme.domain.model.QuestionEditorPage;
import com.joutio.theme.domain.model.QuestionReportSort;
import com.joutio.theme.domain.model.QuestionReportStats;
import com.joutio.theme.domain.model.QuestionReportSummaryFilter;
import com.joutio.theme.domain.query.QuestionQuery;
import com.joutio.theme.domain.query.QuestionReportQuery;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Lectures de la console ({@code ROLE_ADMIN}, avenant du 2026-12-02 de l'ADR 0002) : non vivantes, chacune relaie
 * <b>une</b> requête de son service propriétaire, sans composition ni mapping. Les pseudonymes et les noms de sujets
 * sont composés par la console à partir des ids.
 */
@Service
public class AdminReads {

    private final QueryGateway queryGateway;

    public AdminReads(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    public CompletableFuture<QuestionEditorPage> questions(QuestionAdminFilter filter, QuestionAdminSort sort,
                                                           int page, int size) {
        return queryGateway.query(new QuestionQuery.GetQuestionAdminPageQuery(filter, sort, page, size),
                QueryResponseTypes.instanceOf(QuestionEditorPage.class));
    }

    public CompletableFuture<AdminQuestionDetailResponse> question(String questionId) {
        return queryGateway.query(new QuestionQuery.GetQuestionAdminDetailQuery(questionId),
                QueryResponseTypes.instanceOf(AdminQuestionDetailResponse.class));
    }

    public CompletableFuture<List<AdminTopicOptionResponse>> topicOptions() {
        return queryGateway.query(new TopicQuery.GetAdminTopicOptionsQuery(),
                QueryResponseTypes.multipleInstancesOf(AdminTopicOptionResponse.class));
    }

    public CompletableFuture<QuestionEditorPage> reportedQuestions(QuestionReportSummaryFilter filter,
                                                                   QuestionReportSort sort, int page, int size) {
        return queryGateway.query(new QuestionReportQuery.GetReportedQuestionPageQuery(filter, sort, page, size),
                QueryResponseTypes.instanceOf(QuestionEditorPage.class));
    }

    public CompletableFuture<QuestionReportStats> questionReportStats() {
        return queryGateway.query(new QuestionReportQuery.GetQuestionReportStatsQuery(),
                QueryResponseTypes.instanceOf(QuestionReportStats.class));
    }

    public CompletableFuture<AdminUserPage> reportedUsers(UserReportSummaryFilter filter, UserReportSort sort,
                                                          int page, int size) {
        return queryGateway.query(new UserReportQuery.GetReportedUserPageQuery(filter, sort, page, size),
                QueryResponseTypes.instanceOf(AdminUserPage.class));
    }

    public CompletableFuture<UserReportStats> userReportStats() {
        return queryGateway.query(new UserReportQuery.GetUserReportStatsQuery(),
                QueryResponseTypes.instanceOf(UserReportStats.class));
    }

    public CompletableFuture<AdminUserPage> users(AdminUserFilter filter, int page, int size) {
        return queryGateway.query(new UserQuery.GetAdminUserPageQuery(filter, page, size),
                QueryResponseTypes.instanceOf(AdminUserPage.class));
    }

    public CompletableFuture<AdminUserDetailResponse> user(String userId) {
        return queryGateway.query(new UserQuery.GetAdminUserDetailQuery(userId),
                QueryResponseTypes.instanceOf(AdminUserDetailResponse.class));
    }

    /** Recherche par pseudonyme chez player ; la console passe ensuite les ids au catalogue des comptes. */
    public CompletableFuture<List<ProfileResponse>> playerSuggestions(String query, int limit) {
        return queryGateway.query(new ProfileQuery.GetProfileSuggestionsQuery(query, limit),
                QueryResponseTypes.multipleInstancesOf(ProfileResponse.class));
    }
}
