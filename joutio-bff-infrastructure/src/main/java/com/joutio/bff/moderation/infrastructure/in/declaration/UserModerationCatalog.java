package com.joutio.bff.moderation.infrastructure.in.declaration;

import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.moderation.application.port.in.SearchAdminUsersUseCase;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.GetAdminUserDetailRequest;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.GetProfileSuggestionsRequest;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.GrantPremiumRequest;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.ReinstateUserRequest;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.ResolveUserReportRequest;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.RevokePremiumRequest;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.SearchAdminUsersRequest;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.SearchUserReportsRequest;
import com.joutio.bff.moderation.infrastructure.in.declaration.request.SuspendUserRequest;
import com.joutio.identity.domain.query.AdminUser;
import com.joutio.identity.domain.query.AdminUserDetail;
import com.joutio.identity.domain.query.UserReportQuery;
import com.joutio.identity.domain.query.UserReportStats;
import com.joutio.player.domain.query.PlayerProfile;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Modération des comptes (avenant du 2026-12-02 de l'ADR 0002), réservée aux administrateurs. Les invariants (compte
 * système protégé, compte déjà suspendu, échéance dans le futur) sont vérifiés par {@code UserAggregate} ; la
 * résolution d'un signalement déjà clos est sans effet.
 */
@Configuration(proxyBeanMethods = false)
@PrimaryAdapter
public class UserModerationCatalog {

    @Bean
    CommandDeclaration<SuspendUserRequest> suspendUser() {
        return CommandDeclaration.of("suspend-user", SuspendUserRequest.class, (admin, body) -> body.toCommand(admin))
                .admin();
    }

    @Bean
    CommandDeclaration<ReinstateUserRequest> reinstateUser() {
        return CommandDeclaration.of("reinstate-user", ReinstateUserRequest.class, (admin, body) -> body.toCommand(admin))
                .admin();
    }

    /** Support, testeurs, gestes commerciaux : source {@code MANUAL}. */
    @Bean
    CommandDeclaration<GrantPremiumRequest> grantPremium() {
        return CommandDeclaration.of("grant-premium", GrantPremiumRequest.class, (admin, body) -> body.toCommand(admin))
                .admin();
    }

    @Bean
    CommandDeclaration<RevokePremiumRequest> revokePremium() {
        return CommandDeclaration.of("revoke-premium", RevokePremiumRequest.class, (admin, body) -> body.toCommand(admin))
                .admin();
    }

    @Bean
    CommandDeclaration<ResolveUserReportRequest> resolveUserReport() {
        return CommandDeclaration.of("resolve-user-report", ResolveUserReportRequest.class, (admin, body) -> body.toCommand(admin))
                .admin();
    }

    /** Le catalogue des comptes, les plus récents d'abord. */
    @Bean
    public QueryDeclaration<SearchAdminUsersRequest> adminUsers(SearchAdminUsersUseCase adminUsers) {
        return QueryDeclaration.page("admin-users", SearchAdminUsersRequest.class, AdminUser.class)
                .prepared((_, params) -> adminUsers.search(params.toQuery()))
                .admin();
    }

    /** La file des joueurs signalés, groupée par joueur. */
    @Bean
    QueryDeclaration<SearchUserReportsRequest> adminUserReports() {
        return QueryDeclaration.page("admin-user-reports", SearchUserReportsRequest.class, AdminUser.class)
                .query((_, params) -> params.toQuery().toAdminUserPageQuery())
                .admin();
    }

    @Bean
    QueryDeclaration<GetAdminUserDetailRequest> adminUser() {
        return QueryDeclaration.one("admin-user", GetAdminUserDetailRequest.class, AdminUserDetail.class)
                .query((_, params) -> params.toQuery())
                .admin();
    }

    @Bean
    QueryDeclaration<QueryDeclaration.NoParams> adminUserReportStats() {
        return QueryDeclaration.one("admin-user-report-stats", QueryDeclaration.NoParams.class, UserReportStats.class)
                .query((_, _) -> new UserReportQuery.GetUserReportStatsQuery())
                .admin();
    }

    /** Recherche par pseudonyme chez player ; la console passe ensuite les ids à {@code admin-users}. */
    @Bean
    QueryDeclaration<GetProfileSuggestionsRequest> adminPlayerSuggestions() {
        return QueryDeclaration.list("admin-player-suggestions", GetProfileSuggestionsRequest.class, PlayerProfile.class)
                .query((_, params) -> params.toQuery())
                .admin();
    }
}
