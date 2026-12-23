package com.joutio.bff.upstream;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.AdminUser;
import com.joutio.identity.domain.query.AdminUserDetail;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.identity.domain.query.UserReportQuery;
import com.joutio.identity.domain.query.UserReportStats;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.concurrent.CompletableFuture;

/** Le compte du joueur, et les lectures de la console, tels qu'identity les sert. */
@Component
public class AccountReads {

    private final QueryGateway queries;

    public AccountReads(QueryGateway queries) {
        this.queries = queries;
    }

    /** Le compte du joueur, {@code null} pour un compte qu'identity ne connaît pas. */
    public CompletableFuture<@Nullable UserAccount> account(UserIdentifier playerId) {
        return queries.query(new UserQuery.GetUserQuery(playerId), QueryResponseTypes.instanceOf(UserAccount.class));
    }

    // ============================== Console ==============================

    /** Une page du catalogue des comptes, avec leurs compteurs de signalements. */
    public CompletableFuture<SearchResponse<AdminUser>> adminUsers(SearchRequest request) {
        return queries.query(new UserQuery.GetAdminUserPageQuery(request),
                QueryResponseTypes.searchResponseOf(AdminUser.class));
    }

    /** Le dossier d'un compte ; refusé pour un compte inconnu ({@code urn:joutio:user:notFound}). */
    public CompletableFuture<AdminUserDetail> adminUser(UserIdentifier userId) {
        return queries.query(new UserQuery.GetAdminUserDetailQuery(userId),
                QueryResponseTypes.instanceOf(AdminUserDetail.class));
    }

    /** Les compteurs de la modération des comptes. */
    public CompletableFuture<UserReportStats> userReportStats() {
        return queries.query(new UserReportQuery.GetUserReportStatsQuery(),
                QueryResponseTypes.instanceOf(UserReportStats.class));
    }

    /** Le compte du joueur à chaque changement (Premium, suspension, date de naissance, CGU), à partir de maintenant. */
    public Flux<UserAccount> watchAccount(UserIdentifier playerId) {
        return SubscriptionQueries.updates(queries, new UserQuery.WatchAccountQuery(playerId),
                QueryResponseTypes.instanceOf(UserAccount.class), QueryResponseTypes.instanceOf(UserAccount.class));
    }
}
