package com.joutio.bff.application;

import com.joutio.bff.application.problem.BffError;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.User;
import com.joutio.identity.domain.query.UserQuery;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import static com.joutio.bff.application.problem.ProblemConditions.problem;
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

    private static final User ACCOUNT = new User("u1", "u1@joutio.io", Set.of(), Instant.parse("2026-01-01T00:00:00Z"));

    private final IdentityAuthClient auth = mock(IdentityAuthClient.class);
    private final QueryGateway queryGateway = mock(QueryGateway.class);
    private final AccountDeletionService service = new AccountDeletionService(auth, queryGateway);

    @Test
    void prepares_the_deletion_once_the_code_is_verified() {
        account(ACCOUNT);
        when(auth.verifyAccountDeletionCode("u1@joutio.io", "123456"))
                .thenReturn(CompletableFuture.completedFuture(null));

        UserCommand.DeleteAccountCommand command = service.command("u1", "123456").join();

        assertThat(command.userId()).isEqualTo("u1");
    }

    @Test
    void a_rejected_code_is_an_invalid_deletion_code() {
        account(ACCOUNT);
        when(auth.verifyAccountDeletionCode("u1@joutio.io", "000000"))
                .thenReturn(CompletableFuture.failedFuture(new IdentityAuthClient.AccountDeletionCodeRejected()));

        assertThatThrownBy(() -> service.command("u1", "000000").join())
                .cause().is(problem(BffError.INVALID_ACCOUNT_DELETION_CODE));
    }

    @Test
    void waits_until_identity_has_projected_the_deletion() {
        account(ACCOUNT, ACCOUNT.withStatus(AccountStatus.DELETED, null));

        service.awaitDeleted("u1").join();

        verify(queryGateway, times(2)).query(isA(UserQuery.FindUserQuery.class), any(ResponseType.class));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void account(User first, User... next) {
        CompletableFuture[] following = java.util.Arrays.stream(next)
                .map(user -> CompletableFuture.completedFuture(Optional.of(user)))
                .toArray(CompletableFuture[]::new);
        when((CompletableFuture) queryGateway.query(isA(UserQuery.FindUserQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(Optional.of(first)), following);
    }
}
