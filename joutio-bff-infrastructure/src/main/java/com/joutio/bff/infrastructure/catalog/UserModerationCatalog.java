package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.command.Command;
import com.joutio.bff.application.problem.BffError;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.command.UserReportCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.identifier.UserReportThreadIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.PremiumSource;
import com.joutio.identity.domain.model.SuspensionReinstatementReason;
import com.joutio.identity.domain.model.UserReportResolution;
import com.joutio.identity.domain.model.UserSuspensionReason;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.UUID;
import java.time.Instant;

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
}
