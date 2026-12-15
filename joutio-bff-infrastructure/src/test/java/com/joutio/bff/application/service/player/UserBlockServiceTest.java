package com.joutio.bff.application.service.player;

import com.joutio.bff.domain.exception.BffError;
import com.joutio.player.domain.query.RelationQuery;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static com.joutio.bff.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UserBlockServiceTest {

    private final QueryGateway queryGateway = mock(QueryGateway.class);
    private final UserBlockService service = new UserBlockService(queryGateway);

    @Test
    @SuppressWarnings("unchecked")
    void requireNotBlocked_refusesAPlayerInABlockRelation() {
        when(queryGateway.query(any(RelationQuery.GetBlockRelationsQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(List.of(new com.joutio.player.domain.identifier.PlayerIdentifier("other"))));

        assertThatThrownBy(() -> service.requireNotBlocked("me", "other").join())
                .isInstanceOf(CompletionException.class)
                .cause().is(problem(BffError.PLAYER_UNAVAILABLE));
    }

    @Test
    @SuppressWarnings("unchecked")
    void requireNotBlocked_letsOtherPlayersThrough() {
        when(queryGateway.query(any(RelationQuery.GetBlockRelationsQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(List.of(new com.joutio.player.domain.identifier.PlayerIdentifier("someone-else"))));

        assertThatCode(() -> service.requireNotBlocked("me", "other").join()).doesNotThrowAnyException();
    }
}
