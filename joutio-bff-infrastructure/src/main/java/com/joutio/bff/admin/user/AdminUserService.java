package com.joutio.bff.admin.user;

import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.bff.upstream.AccountReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.query.AdminUser;
import com.joutio.identity.domain.query.AdminUserDetail;
import com.joutio.identity.domain.query.UserReport;
import com.joutio.identity.domain.query.UserReportStats;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.PageRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerProfile;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

/**
 * Lit les comptes de la console chez identity et les compose avec les profils de player : catalogue, file des joueurs
 * signalés, dossier d'un compte et compteurs.
 */
@Service
public class AdminUserService {

    /** Le nombre de joueurs qu'une recherche par pseudonyme cherche dans le catalogue. */
    private static final int PSEUDONYM_MATCHES = 50;
    private static final Pattern USER_ID = Pattern.compile(
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$", Pattern.CASE_INSENSITIVE);

    private final AccountReads accounts;
    private final PlayerReads players;

    public AdminUserService(AccountReads accounts, PlayerReads players) {
        this.accounts = accounts;
        this.players = players;
    }

    /**
     * Le catalogue des comptes, les plus récents d'abord : un terme avec {@code @} cherche dans les e-mails, un id le
     * désigne exactement ; tout autre terme est un pseudonyme, que player résout en comptes.
     */
    public CompletableFuture<SearchResponse<AdminUserRow>> users(AdminUsersScreenRequest request) {
        PageRequest page = ScreenPages.of(request.page(), request.size());
        String term = termOf(request.q());
        if (term == null || term.contains("@") || USER_ID.matcher(term).matches()) {
            return rows(accounts.adminUsers(catalogueOf(identityFilter(term), request, page)));
        }
        return players.suggestions(term, PSEUDONYM_MATCHES).thenCompose(found -> {
            if (found.isEmpty()) {
                return CompletableFuture.completedFuture(ScreenPages.empty(page));
            }
            List<String> userIds = found.stream().map(profile -> profile.playerId().value()).toList();
            return rows(accounts.adminUsers(catalogueOf(SearchRules.in("userId", userIds), request, page)));
        });
    }

    /** La file des joueurs signalés, groupée par joueur. */
    public CompletableFuture<SearchResponse<AdminUserRow>> reports(AdminUserReportsScreenRequest request) {
        String counted = "openReports";
        if (request.queue() == UserReportQueue.ALL) {
            counted = "totalReports";
        }
        List<FilterRequest> filters = new ArrayList<>();
        filters.add(SearchRules.greaterThan(counted, 0));
        if (Boolean.TRUE.equals(request.suspendedOnly())) {
            filters.add(SearchRules.equalTo("status", AccountStatus.SUSPENDED.name()));
        }
        String order = "lastReportedAt";
        if (request.sort() == UserReportSort.MOST_REPORTS) {
            order = "openReports";
        }
        return rows(accounts.adminUsers(SearchRules.of(filters, SearchRules.descending(order),
                ScreenPages.of(request.page(), request.size()))));
    }

    /** Le dossier d'un compte, avec le profil du joueur et la carte de chaque signalant. */
    public CompletableFuture<AdminUserDossier> dossier(UserIdentifier userId) {
        CompletableFuture<AdminUserDetail> detail = accounts.adminUser(userId);
        CompletableFuture<@Nullable PlayerProfile> profile = players.profile(userId);
        CompletableFuture<Map<String, PlayerCard>> reporters = detail.thenCompose(found -> players
                .profiles(found.reports().stream().map(UserReport::reporterId).map(UserIdentifier::value)
                        .distinct().toList())
                .thenApply(PlayerCard::byId));
        return CompletableFuture.allOf(detail, profile, reporters).thenApply(_ ->
                AdminUserDossier.of(detail.join(), profile.join(), reporters.join()));
    }

    public CompletableFuture<UserReportStats> stats() {
        return accounts.userReportStats();
    }

    /** Une page de comptes, chacun avec sa carte de joueur. */
    private CompletableFuture<SearchResponse<AdminUserRow>> rows(CompletableFuture<SearchResponse<AdminUser>> page) {
        return page.thenCompose(found -> players
                .profiles(found.content().stream().map(account -> account.userId().value()).toList())
                .thenApply(profiles -> {
                    Map<String, PlayerCard> cards = PlayerCard.byId(profiles);
                    return found.map(account -> AdminUserRow.of(account, cards));
                }));
    }

    private static SearchRequest catalogueOf(@Nullable FilterRequest selection, AdminUsersScreenRequest request,
                                             PageRequest page) {
        List<FilterRequest> filters = new ArrayList<>();
        if (selection != null) {
            filters.add(selection);
        }
        if (request.status() != null) {
            filters.add(SearchRules.equalTo("status", request.status().name()));
        }
        if (Boolean.TRUE.equals(request.reportedOnly())) {
            filters.add(SearchRules.greaterThan("totalReports", 0));
        }
        return SearchRules.of(filters, SearchRules.descending("createdAt"), page);
    }

    /** Le filtre d'identity d'un terme : fragment d'e-mail ou id exact ; aucun sans terme. */
    private static @Nullable FilterRequest identityFilter(@Nullable String term) {
        if (term == null) {
            return null;
        }
        if (term.contains("@")) {
            return SearchRules.contains("email", term.toLowerCase(Locale.ROOT));
        }
        return SearchRules.equalTo("userId", term);
    }

    private static @Nullable String termOf(@Nullable String q) {
        if (q == null || q.isBlank()) {
            return null;
        }
        return q.trim();
    }
}
