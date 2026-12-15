package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.query.Searches;
import com.joutio.bff.application.command.Command;
import com.joutio.bff.domain.exception.BffError;
import com.joutio.bff.application.query.Read;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.command.UserReportCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import com.joutio.identity.domain.model.UserReportResolution;
import com.joutio.identity.domain.model.UserSuspensionReason;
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
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Modération des comptes (avenant du 2026-12-02 de l'ADR 0002), réservée aux administrateurs. Les invariants (compte
 * système protégé, compte déjà suspendu, échéance dans le futur) sont vérifiés par {@code UserAggregate} ; la
 * résolution d'un signalement déjà clos est sans effet.
 */
@Configuration(proxyBeanMethods = false)
public class UserModerationCatalog {

    /** 3650 jours. */
    static final int MAX_SUSPENSION_HOURS = 3650 * 24;

    /** {@code durationHours} : durée d'une suspension temporaire ; absente pour une suspension définitive. */
    public record SuspendUserRequest(
            @NotBlank String userId,
            @NotNull UserSuspensionReason reason,
            @Nullable @Size(max = ModerationNote.MAX_LENGTH) String note,
            @Nullable Integer durationHours,
            boolean permanent) {
    }

    public record ReinstateUserRequest(@NotBlank String userId,
                                       @Nullable @Size(max = ModerationNote.MAX_LENGTH) String note) {
    }

    /** {@code premiumUntil} absent : sans échéance. */
    public record GrantPremiumRequest(@NotBlank String userId, @Nullable Instant premiumUntil) {
    }

    public record RevokePremiumRequest(@NotBlank String userId,
                                       @Nullable @Size(max = ModerationNote.MAX_LENGTH) String note) {
    }

    /** Un signalement, par son fil ({@code threadId} du signalement lu dans le dossier). */
    public record ResolveUserReportRequest(
            @NotBlank String threadId,
            @NotBlank String reportId,
            @NotNull UserReportResolution resolution,
            @Nullable @Size(max = ModerationNote.MAX_LENGTH) String note) {
    }

    @Bean
    Command<SuspendUserRequest> suspendUser() {
        return Command.of("suspend-user", SuspendUserRequest.class, (admin, body) -> {
            Instant now = Instant.now();
            return new UserCommand.SuspendUserCommand(
                    new UserIdentifier(body.userId()),
                    new UserSuspensionIdentifier(UUID.randomUUID().toString()),
                    body.reason(),
                    note(body.note()),
                    new UserIdentifier(admin),
                    suspensionEnd(now, body),
                    now);
        }).admin();
    }

    @Bean
    Command<ReinstateUserRequest> reinstateUser() {
        return Command.of("reinstate-user", ReinstateUserRequest.class, (admin, body) ->
                new UserCommand.ReinstateUserCommand(
                        new UserIdentifier(body.userId()),
                        SuspensionReinstatementReason.MANUAL,
                        note(body.note()),
                        new UserIdentifier(admin),
                        Instant.now())).admin();
    }

    /** Support, testeurs, gestes commerciaux : source {@code MANUAL}. */
    @Bean
    Command<GrantPremiumRequest> grantPremium() {
        return Command.of("grant-premium", GrantPremiumRequest.class, (admin, body) ->
                new UserCommand.GrantPremiumCommand(
                        new UserIdentifier(body.userId()),
                        new UserPremiumIdentifier(UUID.randomUUID().toString()),
                        PremiumSource.MANUAL,
                        body.premiumUntil(),
                        new UserIdentifier(admin),
                        Instant.now())).admin();
    }

    @Bean
    Command<RevokePremiumRequest> revokePremium() {
        return Command.of("revoke-premium", RevokePremiumRequest.class, (admin, body) ->
                new UserCommand.RevokePremiumCommand(
                        new UserIdentifier(body.userId()),
                        note(body.note()),
                        new UserIdentifier(admin),
                        Instant.now())).admin();
    }

    @Bean
    Command<ResolveUserReportRequest> resolveUserReport() {
        return Command.of("resolve-user-report", ResolveUserReportRequest.class, (admin, body) ->
                new UserReportCommand.ResolveUserReportCommand(
                        new UserReportThreadIdentifier(body.threadId()),
                        new UserReportIdentifier(body.reportId()),
                        body.resolution(),
                        new UserIdentifier(admin),
                        note(body.note()),
                        Instant.now())).admin();
    }

    static @Nullable Instant suspensionEnd(Instant now, SuspendUserRequest request) {
        Integer hours = request.durationHours();
        if (request.permanent()) {
            if (hours != null) {
                throw BffError.INVALID_SUSPENSION_REQUEST.problem(
                        "Une suspension définitive ne doit pas porter de durée");
            }
            return null;
        }
        if (hours == null || hours <= 0) {
            throw BffError.INVALID_SUSPENSION_REQUEST.problem(
                    "Une suspension temporaire doit porter une durée strictement positive");
        }
        if (hours > MAX_SUSPENSION_HOURS) {
            throw BffError.INVALID_SUSPENSION_REQUEST.problem("La durée maximale d'une suspension est de 3650 jours");
        }
        return now.plus(Duration.ofHours(hours));
    }

    private static @Nullable ModerationNote note(@Nullable String note) {
        if (note == null || note.isBlank()) {
            return null;
        }
        return new ModerationNote(note);
    }

    /** Une file de signalements : les ouverts seulement, ou tout ce qui a été signalé. */
    public enum UserReportQueue {
        OPEN,
        ALL
    }

    /** Tri d'une file de signalements. */
    public enum UserReportSort {
        /** Le dernier signalement le plus récent d'abord. */
        RECENT_REPORT,
        /** Le plus de signalements ouverts d'abord. */
        MOST_REPORTS
    }

    /**
     * Le catalogue des comptes : {@code q} est un fragment d'e-mail (avec {@code @}) ou un id exact ; {@code userIds}
     * restreint aux comptes trouvés par pseudonyme ({@code admin-player-suggestions}), vide = aucun.
     */
    public record AdminUsersParams(@Nullable String q,
                                   @Nullable List<String> userIds,
                                   @Nullable AccountStatus status,
                                   @Nullable Boolean reportedOnly,
                                   @Nullable @Min(0) Integer page,
                                   @Nullable @Min(1) @Max(100) Integer size) {

        public AdminUsersParams {
            reportedOnly = Objects.requireNonNullElse(reportedOnly, false);
            page = Objects.requireNonNullElse(page, 0);
            size = Objects.requireNonNullElse(size, 20);
        }
    }

    public record AdminUserReportsParams(@Nullable UserReportQueue status,
                                         @Nullable Boolean suspended,
                                         @Nullable UserReportSort sort,
                                         @Nullable @Min(0) Integer page,
                                         @Nullable @Min(1) @Max(100) Integer size) {

        public AdminUserReportsParams {
            status = Objects.requireNonNullElse(status, UserReportQueue.OPEN);
            suspended = Objects.requireNonNullElse(suspended, false);
            sort = Objects.requireNonNullElse(sort, UserReportSort.RECENT_REPORT);
            page = Objects.requireNonNullElse(page, 0);
            size = Objects.requireNonNullElse(size, 20);
        }
    }

    public record AdminUserParams(@NotBlank String userId) {
    }

    public record AdminPlayerSuggestionsParams(@NotBlank String q, @Nullable @Min(1) @Max(50) Integer limit) {

        public AdminPlayerSuggestionsParams {
            limit = Objects.requireNonNullElse(limit, 20);
        }
    }

    @Bean
    Read<AdminUsersParams> adminUsers(QueryGateway queryGateway) {
        return Read.page("admin-users", AdminUsersParams.class, AdminUser.class)
                .prepared((_, params) -> {
                    if (params.userIds() != null && params.userIds().isEmpty()) {
                        return CompletableFuture.completedFuture(new SearchResponse<AdminUser>(
                                List.of(), params.page(), params.size(), 0, 0, List.of(), true, true, true));
                    }
                    List<FilterRequest> filters = new ArrayList<>();
                    if (params.q() != null && !params.q().isBlank()) {
                        String text = params.q().trim();
                        if (text.contains("@")) {
                            filters.add(Searches.contains("email", text.toLowerCase(Locale.ROOT)));
                        } else {
                            filters.add(Searches.equalTo("userId", text));
                        }
                    }
                    if (params.userIds() != null) {
                        filters.add(Searches.in("userId", params.userIds()));
                    }
                    if (params.status() != null) {
                        filters.add(Searches.equalTo("status", params.status().name()));
                    }
                    if (params.reportedOnly()) {
                        filters.add(Searches.greaterThan("totalReports", 0));
                    }
                    SearchRequest request = Searches.of(
                            filters,
                            Searches.descending("createdAt"),
                            params.page(),
                            params.size());
                    return queryGateway.query(
                            new UserQuery.GetAdminUserPageQuery(request),
                            QueryResponseTypes.searchResponseOf(AdminUser.class));
                })
                .admin();
    }

    /** La file des joueurs signalés, groupée par joueur. */
    @Bean
    Read<AdminUserReportsParams> adminUserReports() {
        return Read.page("admin-user-reports", AdminUserReportsParams.class, AdminUser.class)
                .query((_, params) -> {
                    String counted = "totalReports";
                    if (params.status() == UserReportQueue.OPEN) {
                        counted = "openReports";
                    }
                    List<FilterRequest> filters = new ArrayList<>();
                    filters.add(Searches.greaterThan(counted, 0));
                    if (params.suspended()) {
                        filters.add(Searches.equalTo("status", AccountStatus.SUSPENDED.name()));
                    }
                    SortRequest order = Searches.descending("lastReportedAt");
                    if (params.sort() == UserReportSort.MOST_REPORTS) {
                        order = Searches.descending("openReports");
                    }
                    return new UserQuery.GetAdminUserPageQuery(
                            Searches.of(filters, order, params.page(), params.size()));
                })
                .admin();
    }

    @Bean
    Read<AdminUserParams> adminUser() {
        return Read.one("admin-user", AdminUserParams.class, AdminUserDetail.class)
                .query((_, params) -> new UserQuery.GetAdminUserDetailQuery(new UserIdentifier(params.userId())))
                .admin();
    }

    @Bean
    Read<Read.NoParams> adminUserReportStats() {
        return Read.one("admin-user-report-stats", Read.NoParams.class, UserReportStats.class)
                .query((_, _) -> new UserReportQuery.GetUserReportStatsQuery())
                .admin();
    }

    /** Recherche par pseudonyme chez player ; la console passe ensuite les ids à {@code admin-users}. */
    @Bean
    Read<AdminPlayerSuggestionsParams> adminPlayerSuggestions() {
        return Read.list("admin-player-suggestions", AdminPlayerSuggestionsParams.class, PlayerProfile.class)
                .query((_, params) -> new ProfileQuery.GetProfileSuggestionsQuery(params.q().trim(), params.limit()))
                .admin();
    }
}
