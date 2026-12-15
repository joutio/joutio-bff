package com.joutio.bff.application.service.account;

import com.joutio.bff.domain.port.out.IdentityAuthPort;

import com.joutio.bff.domain.exception.BffError;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.identity.domain.query.UserQuery;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import static com.joutio.bff.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccountDeletionServiceTest {

    private static final UserAccount ACCOUNT = account(AccountStatus.ACTIVE);

    private final IdentityAuthPort auth = mock(IdentityAuthPort.class);
    private final QueryGateway queryGateway = mock(QueryGateway.class);
    private final AccountDeletionService service = new AccountDeletionService(auth, queryGateway);

    @Test
    void prepares_the_deletion_once_the_code_is_verified() {
        account(ACCOUNT);
        when(auth.verifyAccountDeletionCode("u1@joutio.io", "123456"))
                .thenReturn(CompletableFuture.completedFuture(null));

        UserCommand.DeleteAccountCommand command = service.command("u1", "123456").join();

        assertThat(command.userId()).isEqualTo(new UserIdentifier("u1"));
    }

    @Test
    void a_rejected_code_is_an_invalid_deletion_code() {
        account(ACCOUNT);
        when(auth.verifyAccountDeletionCode("u1@joutio.io", "000000"))
                .thenReturn(CompletableFuture.failedFuture(new IdentityAuthPort.AccountDeletionCodeRejected()));

        assertThatThrownBy(() -> service.command("u1", "000000").join())
                .cause().is(problem(BffError.INVALID_ACCOUNT_DELETION_CODE));
    }

    @Test
    void waits_until_identity_has_projected_the_deletion() {
        account(ACCOUNT, account(AccountStatus.DELETED));

        service.awaitDeleted("u1").join();

        verify(queryGateway, times(2)).query(isA(UserQuery.GetUserQuery.class), any(ResponseType.class));
    }

    private static UserAccount account(AccountStatus status) {
        return new UserAccount(
                new UserIdentifier("u1"),
                new EmailAddress("u1@joutio.io"),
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

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void account(UserAccount first, UserAccount... next) {
        CompletableFuture[] following = java.util.Arrays.stream(next)
                .map(CompletableFuture::completedFuture)
                .toArray(CompletableFuture[]::new);
        when((CompletableFuture) queryGateway.query(isA(UserQuery.GetUserQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(first), following);
    }
}
