package com.joutio.bff.catalog.infrastructure.in.declaration.account;

import com.joutio.bff.account.application.port.in.AwaitAccountDeletionUseCase;
import com.joutio.bff.account.application.port.in.ConfirmAccountDeletionUseCase;
import com.joutio.bff.account.domain.model.AwaitAccountDeletionQuery;
import com.joutio.bff.catalog.domain.declaration.Access;
import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import com.joutio.bff.catalog.infrastructure.in.declaration.account.request.AcceptTermsRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.account.request.ConfirmAccountDeletionRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.account.request.UpdateBirthDateRequest;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.AccountPolicy;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.identity.domain.query.UserStatus;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** Compte (identity) : le compte privé du joueur, le statut public de chacun, et les commandes du compte. */
@Configuration(proxyBeanMethods = false)
@PrimaryAdapter
public class AccountCatalog {

    /**
     * Le compte vu par son joueur ({@link UserAccount}). Le client le juge avec les règles en vigueur
     * ({@code GET /api/account-policy}).
     */
    @Bean
    SubscribableQueryDeclaration<UserAccount> account() {
        return SubscribableQueryDeclaration.of("account",
                        key -> new UserQuery.GetUserQuery(new UserIdentifier(key)),
                        UserAccount.class)
                .access(Access.SELF);
    }

    /** Ce que les autres joueurs voient du compte : suspendu, Premium ; {@code null} pour un compte supprimé. */
    @Bean
    SubscribableQueryDeclaration<UserStatus> userStatus() {
        return SubscribableQueryDeclaration.of("user-status",
                        key -> new UserQuery.GetUserStatusQuery(new UserIdentifier(key)),
                        UserStatus.class)
                .access(Access.AUTHENTICATED);
    }

    /** Date de naissance privée, 15 ans minimum (identity). */
    @Bean
    CommandDeclaration<UpdateBirthDateRequest> setBirthDate() {
        return CommandDeclaration.of("set-birth-date", UpdateBirthDateRequest.class,
                (session, body) -> body.toCommand(session));
    }

    /** Acceptation explicite d'une version des CGU (preuve du consentement, conservée dans identity). */
    @Bean
    CommandDeclaration<AcceptTermsRequest> acceptTerms() {
        return CommandDeclaration.of("accept-terms", AcceptTermsRequest.class,
                (session, body) -> body.toCommand(session));
    }

    /**
     * Suppression définitive, après vérification du code OTP demandé par {@code POST /api/me/deletion-code} ; répond
     * une fois la suppression projetée par identity.
     */
    @Bean
    CommandDeclaration<ConfirmAccountDeletionRequest> deleteAccount(ConfirmAccountDeletionUseCase confirmAccountDeletion,
                                                                    AwaitAccountDeletionUseCase awaitAccountDeletion,
                                                                    Clock clock) {
        return CommandDeclaration.prepared("delete-account", ConfirmAccountDeletionRequest.class,
                        (session, body) -> confirmAccountDeletion.confirm(body.toCommand(session, clock.instant())))
                .then(session -> awaitAccountDeletion.awaitDeleted(new AwaitAccountDeletionQuery(session.userId())));
    }

    /** CGU en vigueur et date depuis laquelle la date de naissance est exigée, communes à tous. */
    @Bean
    QueryDeclaration<QueryDeclaration.NoParams> accountPolicy() {
        return QueryDeclaration.one("account-policy", QueryDeclaration.NoParams.class, AccountPolicy.class)
                .query((_, _) -> new UserQuery.GetAccountPolicyQuery());
    }
}
