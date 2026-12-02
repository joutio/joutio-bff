package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.query.Access;
import com.joutio.bff.application.query.Query;
import com.joutio.identity.domain.model.AccountResponse;
import com.joutio.identity.domain.model.PlayerStatusResponse;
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

    @Bean
    Query<AccountResponse, AccountResponse> account() {
        return Query.of("account", UserQuery.GetAccountQuery::new, AccountResponse.class, AccountResponse::version)
                .access(Access.SELF);
    }

    /** Ce que les autres joueurs voient du compte : suspendu, Premium. */
    @Bean
    Query<PlayerStatusResponse, PlayerStatusResponse> playerStatus() {
        return Query.of("player-status", UserQuery.GetPlayerStatusQuery::new, PlayerStatusResponse.class,
                        PlayerStatusResponse::version)
                .access(Access.AUTHENTICATED);
    }

    /** Date de naissance privée, 15 ans minimum (identity). */
    @Bean
    Command<BirthDateRequest> setBirthDate() {
        return Command.of("set-birth-date", BirthDateRequest.class,
                (user, body) -> new UserCommand.SetBirthDateCommand(user, body.birthDate(), user, Instant.now()));
    }

    /** Acceptation explicite d'une version des CGU (preuve du consentement, conservée dans identity). */
    @Bean
    Command<TermsRequest> acceptTerms() {
        return Command.of("accept-terms", TermsRequest.class,
                (user, body) -> new UserCommand.AcceptTermsCommand(user, body.version(), Instant.now()));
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
