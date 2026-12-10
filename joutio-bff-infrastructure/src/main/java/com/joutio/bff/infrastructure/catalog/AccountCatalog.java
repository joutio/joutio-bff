package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.query.Access;
import com.joutio.bff.application.query.Query;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.TermsVersion;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.identity.domain.query.UserAccountEvent;
import com.joutio.identity.domain.query.UserStatus;
import com.joutio.identity.domain.query.UserStatusEvent;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.bff.application.AccountDeletionService;
import com.joutio.bff.application.command.Command;
import com.joutio.identity.domain.command.UserCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;
import java.time.LocalDate;

/** Compte (identity) : le compte privé du joueur, le statut public de chacun, et les commandes du compte. */
@Configuration(proxyBeanMethods = false)
public class AccountCatalog {

    public record BirthDateRequest(@NotNull LocalDate birthDate) {
    }

    public record TermsRequest(@NotBlank String version) {
    }

    public record DeleteAccountRequest(@NotBlank String code) {
    }

    /**
     * Le compte vu par son joueur ({@link UserAccount}), puis chacun de ses faits ({@link UserAccountEvent}). Le
     * client le juge avec les règles en vigueur ({@code GET /api/account-policy}).
     */
    @Bean
    Query<UserAccount, UserAccountEvent> account() {
        return Query.events("account",
                        key -> new UserQuery.GetUserQuery(new UserIdentifier(key)),
                        UserAccount.class,
                        UserAccount::version,
                        UserAccountEvent.class)
                .access(Access.SELF);
    }

    /** Ce que les autres joueurs voient du compte : suspendu, Premium ; {@code null} pour un compte supprimé. */
    @Bean
    Query<UserStatus, UserStatusEvent> userStatus() {
        return Query.events("user-status",
                        key -> new UserQuery.GetUserStatusQuery(new UserIdentifier(key)),
                        UserStatus.class,
                        UserStatus::version,
                        UserStatusEvent.class)
                .access(Access.AUTHENTICATED);
    }

    /** Date de naissance privée, 15 ans minimum (identity). */
    @Bean
    Command<BirthDateRequest> setBirthDate() {
        return Command.of("set-birth-date", BirthDateRequest.class,
                (user, body) -> {
                    UserIdentifier userId = new UserIdentifier(user);
                    return new UserCommand.UpdateBirthDateCommand(
                            userId,
                            body.birthDate(),
                            userId,
                            Instant.now());
                });
    }

    /** Acceptation explicite d'une version des CGU (preuve du consentement, conservée dans identity). */
    @Bean
    Command<TermsRequest> acceptTerms() {
        return Command.of("accept-terms", TermsRequest.class,
                (user, body) -> new UserCommand.AcceptTermsCommand(
                        new UserIdentifier(user),
                        new TermsVersion(body.version()),
                        Instant.now()));
    }

    /**
     * Suppression définitive, après vérification du code OTP demandé par {@code POST /api/me/deletion-code} ; répond
     * une fois la suppression projetée par identity.
     */
    @Bean
    Command<DeleteAccountRequest> deleteAccount(AccountDeletionService deletion) {
        return Command.prepared("delete-account", DeleteAccountRequest.class,
                        (user, body) -> deletion.command(user, body.code()))
                .then(deletion::awaitDeleted);
    }
}
