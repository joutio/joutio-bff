package com.joutio.bff.catalog.infrastructure.in.declaration;

import com.joutio.bff.catalog.application.service.ReadService;
import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.catalog.infrastructure.in.api.ReadParamsBinder;
import com.joutio.bff.catalog.infrastructure.in.declaration.game.GameCatalog;
import com.joutio.bff.catalog.infrastructure.out.bus.CatalogBusAdapter;
import com.joutio.bff.moderation.application.service.AdminUserSearchService;
import com.joutio.bff.moderation.infrastructure.in.declaration.UserModerationCatalog;
import com.joutio.bff.moderation.infrastructure.out.identity.AdminUserAdapter;
import com.joutio.bff.account.TestSessions;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.identity.domain.query.AdminUser;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import jakarta.validation.Validation;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Les lectures qui traduisent des paramètres ou préparent une donnée. */
class ReadCatalogTest {

    private final QueryGateway queryGateway = mock(QueryGateway.class);
    private final AdminUserSearchService adminUsers = new AdminUserSearchService(new AdminUserAdapter(queryGateway));

    @Test
    void a_player_history_translates_its_filters_and_sort() {
        when(queryGateway.query(any(), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        read(new GameCatalog().playerGames(), Map.of(
                "userId", List.of("u2"),
                "topicId", List.of("t1"),
                "outcome", List.of("WIN"),
                "sort", List.of("SCORE")));

        ArgumentCaptor<Object> sent = ArgumentCaptor.forClass(Object.class);
        verify(queryGateway).query(sent.capture(), any(ResponseType.class));
        GameQuery.GetPlayerHistoryQuery query = (GameQuery.GetPlayerHistoryQuery) sent.getValue();
        assertThat(query.playerId().value()).isEqualTo("u2");
        assertThat(query.request().filters()).extracting(FilterRequest::property).containsExactly("topicId", "outcome");
        assertThat(query.request().sorts().getFirst().property()).isEqualTo("score");
    }

    @Test
    @SuppressWarnings("unchecked")
    void an_empty_list_of_accounts_matches_none() {
        Object page = read(new UserModerationCatalog().adminUsers(adminUsers), Map.of("userIds", List.of("")));

        assertThat(((SearchResponse<AdminUser>) page).content()).isEmpty();
        verifyNoInteractions(queryGateway);
    }

    private <P> Object read(QueryDeclaration<P> read, Map<String, List<String>> params) {
        ReadService reads = new ReadService(List.of(read), new CatalogBusAdapter(null, null, queryGateway, null, null));
        ReadParamsBinder binder = new ReadParamsBinder(Validation.buildDefaultValidatorFactory().getValidator());
        P bound = binder.bind(read, params);
        return reads.run(read, TestSessions.admin("me"), bound).join();
    }
}
