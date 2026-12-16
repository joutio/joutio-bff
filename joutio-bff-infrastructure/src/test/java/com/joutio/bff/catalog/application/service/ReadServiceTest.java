package com.joutio.bff.catalog.application.service;

import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.catalog.application.port.out.CatalogBusPort;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.session.TestSessions;
import com.joutio.bff.account.domain.model.SessionPlayer;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReadServiceTest {

    record CompletionRequest(String topicId) {
    }

    private final CatalogBusPort bus = mock(CatalogBusPort.class);
    private final QueryDeclaration<CompletionRequest> completion = QueryDeclaration
            .one("topic-completion", CompletionRequest.class, Integer.class)
            .prepared((_, params) -> CompletableFuture.completedFuture(12));
    private final QueryDeclaration<QueryDeclaration.NoParams> staff = QueryDeclaration
            .one("staff", QueryDeclaration.NoParams.class, String.class)
            .prepared((user, _) -> CompletableFuture.completedFuture(user))
            .admin();
    private final ReadService reads = new ReadService(List.of(completion, staff), bus);

    @Test
    void runs_a_read_for_the_caller() {
        CompletionRequest params = new CompletionRequest("t1");
        when(bus.run(completion, TestSessions.player("me"), params)).thenReturn(CompletableFuture.completedFuture(12));

        Object response = reads.run(completion, TestSessions.player("me"), params).join();

        assertThat(response).isEqualTo(12);
    }

    @Test
    void refuses_an_unknown_read() {
        assertThatThrownBy(() -> reads.read("nope", TestSessions.player("me")))
                .is(problem(BffError.UNKNOWN_QUERY));
    }

    @Test
    void keeps_an_admin_read_to_administrators() {
        assertThatThrownBy(() -> reads.read("staff", TestSessions.player("me")))
                .is(problem(BffError.QUERY_FORBIDDEN));
        assertThat(reads.read("staff", TestSessions.admin("admin"))).isSameAs(staff);
    }

    @Test
    void rejects_two_reads_with_the_same_name() {
        List<QueryDeclaration<?>> duplicated = List.of(completion, completion);

        assertThatThrownBy(() -> new ReadService(duplicated, bus))
                .isInstanceOf(IllegalStateException.class);
    }
}
