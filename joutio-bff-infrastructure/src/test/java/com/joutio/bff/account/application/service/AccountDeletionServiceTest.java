package com.joutio.bff.account.application.service;

import com.joutio.bff.account.application.port.out.IdentityAccountPort;
import com.joutio.bff.account.application.port.out.IdentityAuthPort;
import com.joutio.bff.account.domain.command.ConfirmAccountDeletionCommand;
import com.joutio.bff.account.domain.command.RequestAccountDeletionCodeCommand;
import com.joutio.bff.account.domain.model.AccountDeletionCode;
import com.joutio.bff.account.domain.model.AwaitAccountDeletionQuery;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.query.UserAccount;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccountDeletionServiceTest {

    private static final UserIdentifier USER = new UserIdentifier("u1");
    private static final EmailAddress EMAIL = new EmailAddress("u1@joutio.io");
    private static final UserAccount ACCOUNT = account(AccountStatus.ACTIVE);
    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private final IdentityAuthPort auth = mock(IdentityAuthPort.class);
    private final IdentityAccountPort accounts = mock(IdentityAccountPort.class);
    private final AccountDeletionService service = new AccountDeletionService(auth, accounts);

    @Test
    void requests_the_code_for_the_email_of_the_account() {
        account(ACCOUNT);
        when(auth.requestAccountDeletionCode(EMAIL)).thenReturn(CompletableFuture.completedFuture(null));

        service.requestDeletionCode(new RequestAccountDeletionCodeCommand(USER)).join();

        verify(auth).requestAccountDeletionCode(EMAIL);
    }

    @Test
    void prepares_the_deletion_once_the_code_is_verified() {
        account(ACCOUNT);
        AccountDeletionCode code = new AccountDeletionCode("123456");
        when(auth.verifyAccountDeletionCode(EMAIL, code)).thenReturn(CompletableFuture.completedFuture(null));

        UserCommand.DeleteAccountCommand command = service.confirm(new ConfirmAccountDeletionCommand(USER, code, NOW)).join();

        assertThat(command.userId()).isEqualTo(USER);
        assertThat(command.deletedAt()).isEqualTo(NOW);
    }

    @Test
    void a_rejected_code_is_an_invalid_deletion_code() {
        account(ACCOUNT);
        AccountDeletionCode code = new AccountDeletionCode("000000");
        when(auth.verifyAccountDeletionCode(EMAIL, code))
                .thenReturn(CompletableFuture.failedFuture(BffError.INVALID_ACCOUNT_DELETION_CODE.problem()));

        assertThatThrownBy(() -> service.confirm(new ConfirmAccountDeletionCommand(USER, code, NOW)).join())
                .cause().is(problem(BffError.INVALID_ACCOUNT_DELETION_CODE));
    }

    @Test
    void a_blank_code_is_an_invalid_deletion_code() {
        assertThatThrownBy(() -> new AccountDeletionCode(" "))
                .is(problem(BffError.INVALID_ACCOUNT_DELETION_CODE));
    }

    @Test
    void waits_until_identity_has_projected_the_deletion() {
        account(ACCOUNT, account(AccountStatus.DELETED));

        service.awaitDeleted(new AwaitAccountDeletionQuery(USER)).join();

        verify(accounts, times(2)).account(USER);
    }

    private static UserAccount account(AccountStatus status) {
        return new UserAccount(
                USER,
                EMAIL,
                Set.of(),
                Instant.parse("2026-01-01T00:00:00Z"),
                status,
                null,
                null,
                null,
                null,
                null,
                1);
    }

    @SuppressWarnings("unchecked")
    private void account(UserAccount first, UserAccount... next) {
        CompletableFuture<UserAccount>[] following = java.util.Arrays.stream(next)
                .map(CompletableFuture::completedFuture)
                .toArray(CompletableFuture[]::new);
        when(accounts.account(USER)).thenReturn(CompletableFuture.completedFuture(first), following);
    }
}
