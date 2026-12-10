package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.command.Caller;
import com.joutio.bff.application.query.Read;
import com.joutio.bff.application.query.Reads;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.identity.domain.query.AdminUser;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.RelationQuery;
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
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/** Les lectures qui traduisent des paramètres ou préparent une donnée. */
class ReadCatalogTest {

    private final QueryGateway queryGateway = mock(QueryGateway.class);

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
    void a_followed_catalogue_without_any_follow_is_empty_without_reading_theme() {
        when(queryGateway.query(any(RelationQuery.GetFollowedTopicsQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(List.of()));

        Object page = read(new TopicReadCatalog().topics(queryGateway), Map.of("followed", List.of("true")));

        assertThat(((SearchResponse<?>) page).content()).isEmpty();
        verify(queryGateway).query(any(RelationQuery.GetFollowedTopicsQuery.class), any(ResponseType.class));
        verifyNoMoreInteractions(queryGateway);
    }

    @Test
    @SuppressWarnings("unchecked")
    void an_empty_list_of_accounts_matches_none() {
        Object page = read(new UserModerationCatalog().adminUsers(queryGateway), Map.of("userIds", List.of("")));

        assertThat(((SearchResponse<AdminUser>) page).content()).isEmpty();
        verifyNoInteractions(queryGateway);
    }

    private Object read(Read<?> read, Map<String, List<String>> params) {
        Reads reads = new Reads(
                List.of(read),
                queryGateway,
                Validation.buildDefaultValidatorFactory().getValidator());
        return reads.read(read.name(), new Caller("me", true), params).join();
    }
}
