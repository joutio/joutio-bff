package com.joutio.bff.admin.user;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.query.UserReportStats;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Les comptes dans la console : lectures composées et décisions d'identity, au nom de l'administrateur connecté. */
@RestController
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final AdminUserService users;
    private final CommandGateway commands;

    public AdminUserController(AdminUserService users, CommandGateway commands) {
        this.users = users;
        this.commands = commands;
    }

    @GetMapping("/api/admin/users")
    public CompletableFuture<SearchResponse<AdminUserRow>> users(@Valid AdminUsersScreenRequest request) {
        return users.users(request);
    }

    @GetMapping("/api/admin/users/{userId}")
    public CompletableFuture<AdminUserDossier> dossier(@PathVariable String userId) {
        return users.dossier(new UserIdentifier(userId));
    }

    @GetMapping("/api/admin/user-reports")
    public CompletableFuture<SearchResponse<AdminUserRow>> reports(@Valid AdminUserReportsScreenRequest request) {
        return users.reports(request);
    }

    @GetMapping("/api/admin/user-reports/stats")
    public CompletableFuture<UserReportStats> stats() {
        return users.stats();
    }

    @PutMapping("/api/admin/users/{userId}/suspension")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> suspend(@PathVariable String userId,
                                           @Valid @RequestBody SuspendUserRequest request, SessionPlayer admin) {
        return send(request.toCommand(new UserIdentifier(userId),
                new UserSuspensionIdentifier(UUID.randomUUID().toString()), admin.userId()));
    }

    @PutMapping("/api/admin/users/{userId}/reinstatement")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> reinstate(@PathVariable String userId,
                                             @Valid @RequestBody ReinstateUserRequest request, SessionPlayer admin) {
        return send(request.toCommand(new UserIdentifier(userId), admin.userId()));
    }

    @PutMapping("/api/admin/users/{userId}/premium")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> grantPremium(@PathVariable String userId,
                                                @Valid @RequestBody GrantPremiumRequest request, SessionPlayer admin) {
        return send(request.toCommand(new UserIdentifier(userId),
                new UserPremiumIdentifier(UUID.randomUUID().toString()), admin.userId()));
    }

    @DeleteMapping("/api/admin/users/{userId}/premium")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> revokePremium(@PathVariable String userId, SessionPlayer admin) {
        return send(new UserCommand.RevokePremiumCommand(new UserIdentifier(userId), null, admin.userId()));
    }

    @PutMapping("/api/admin/user-report-threads/{threadId}/reports/{reportId}/resolution")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> resolveReport(@PathVariable String threadId, @PathVariable String reportId,
                                                 @Valid @RequestBody ResolveUserReportRequest request,
                                                 SessionPlayer admin) {
        return commands.send(request.toCommand(new UserReportThreadIdentifier(threadId),
                new UserReportIdentifier(reportId), admin.userId())).thenAccept(_ -> {
        });
    }

    private CompletableFuture<Void> send(UserCommand command) {
        return commands.send(command).thenAccept(_ -> {
        });
    }
}
