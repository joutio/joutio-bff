package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.AdminReads;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.AdminUserDetailResponse;
import com.joutio.identity.domain.model.AdminUserFilter;
import com.joutio.identity.domain.model.AdminUserPage;
import com.joutio.identity.domain.model.UserReportSort;
import com.joutio.identity.domain.model.UserReportStats;
import com.joutio.identity.domain.model.UserReportStatus;
import com.joutio.identity.domain.model.UserReportSummaryFilter;
import com.joutio.player.domain.model.ProfileResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/admin} — lectures de la console sur les comptes et leurs signalements ({@code ROLE_ADMIN}) : chacune
 * relaie une requête d'identity ou de player ({@link AdminReads}). Les actions passent par le catalogue des commandes.
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class UserModerationAdminController {

    private static final int MAX_SUGGESTIONS = 50;

    private final AdminReads adminReads;

    public UserModerationAdminController(AdminReads adminReads) {
        this.adminReads = adminReads;
    }

    @GetMapping("/user-reports")
    public CompletableFuture<ResponseEntity<AdminUserPage>> reportedUsers(
            @RequestParam(defaultValue = "OPEN") UserReportStatus status,
            @RequestParam(required = false) Boolean suspended,
            @RequestParam(defaultValue = "RECENT_REPORT") UserReportSort sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return adminReads.reportedUsers(new UserReportSummaryFilter(status, suspended), sort, safePage(page),
                        safeSize(size))
                .thenApply(ResponseEntity::ok);
    }

    @GetMapping("/user-reports/summary")
    public CompletableFuture<ResponseEntity<UserReportStats>> summary() {
        return adminReads.userReportStats().thenApply(ResponseEntity::ok);
    }

    /**
     * Catalogue des comptes : {@code q} est un id exact ou un fragment d'e-mail ; {@code userIds} restreint aux
     * comptes trouvés par pseudonyme ({@code /player-suggestions}), vide = aucun.
     */
    @GetMapping("/users")
    public CompletableFuture<ResponseEntity<AdminUserPage>> users(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) List<String> userIds,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(defaultValue = "false") boolean reportedOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return adminReads.users(new AdminUserFilter(q, userIds, status, reportedOnly), safePage(page), safeSize(size))
                .thenApply(ResponseEntity::ok);
    }

    @GetMapping("/users/{userId}")
    public CompletableFuture<ResponseEntity<AdminUserDetailResponse>> user(@PathVariable String userId) {
        return adminReads.user(userId).thenApply(ResponseEntity::ok);
    }

    @GetMapping("/player-suggestions")
    public CompletableFuture<ResponseEntity<List<ProfileResponse>>> playerSuggestions(
            @RequestParam String q,
            @RequestParam(defaultValue = "20") int limit) {
        return adminReads.playerSuggestions(q.trim(), Math.min(Math.max(limit, 1), MAX_SUGGESTIONS))
                .thenApply(ResponseEntity::ok);
    }

    private static int safeSize(int size) {
        return Math.min(Math.max(size, 1), 100);
    }

    private static int safePage(int page) {
        return Math.max(page, 0);
    }
}
