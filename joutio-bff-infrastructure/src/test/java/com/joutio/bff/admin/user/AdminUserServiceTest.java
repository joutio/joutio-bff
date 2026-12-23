package com.joutio.bff.admin.user;

import com.joutio.bff.upstream.AccountReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.query.AdminUser;
import com.joutio.microservice.core.domain.model.search.FilterOperator;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static com.joutio.bff.screen.ScreenFixtures.NOW;
import static com.joutio.bff.screen.ScreenFixtures.page;
import static com.joutio.bff.screen.ScreenFixtures.profile;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les comptes dans la console : recherche par e-mail, id ou pseudonyme, file des signalés, cartes des joueurs. */
class AdminUserServiceTest {

    private static final String ADA_ID = "6f1c2a7e-8a43-4bde-9a51-0c2f3e4d5b6a";

    private final AccountReads accounts = mock(AccountReads.class);
    private final PlayerReads players = mock(PlayerReads.class);
    private final AdminUserService service = new AdminUserService(accounts, players);

    @BeforeEach
    void setUp() {
        when(accounts.adminUsers(any())).thenReturn(completedFuture(page(1, List.of(account(ADA_ID)))));
        when(players.profiles(anyList())).thenReturn(completedFuture(List.of(profile(ADA_ID, "Ada", false))));
    }

    @Test
    void a_pseudonym_is_resolved_by_player_then_searched_among_the_accounts() {
        when(players.suggestions("ada", 50)).thenReturn(completedFuture(List.of(profile(ADA_ID, "Ada", false))));

        SearchResponse<AdminUserRow> rows = service.users(new AdminUsersScreenRequest(" ada ", null, null, null, null))
                .join();

        FilterRequest selection = searched().filters().getFirst();
        assertThat(selection.property()).isEqualTo("userId");
        assertThat(selection.operator()).isEqualTo(FilterOperator.IN);
        assertThat(selection.values()).containsExactly(ADA_ID);
        assertThat(rows.content()).singleElement().satisfies(row -> {
            assertThat(row.account().userId().value()).isEqualTo(ADA_ID);
            assertThat(row.player()).isNotNull();
            assertThat(row.player().pseudonym()).isEqualTo("Ada");
        });
    }

    @Test
    void a_pseudonym_nobody_carries_answers_an_empty_page_without_asking_identity() {
        when(players.suggestions(anyString(), anyInt())).thenReturn(completedFuture(List.of()));

        SearchResponse<AdminUserRow> rows = service.users(new AdminUsersScreenRequest("zed", null, null, null, null))
                .join();

        assertThat(rows.content()).isEmpty();
        verify(accounts, never()).adminUsers(any());
    }

    @Test
    void a_term_with_an_at_sign_searches_the_emails_in_lower_case() {
        service.users(new AdminUsersScreenRequest("Ada@Joutio", AccountStatus.ACTIVE, true, null, null)).join();

        SearchRequest search = searched();
        assertThat(search.filters()).extracting(FilterRequest::property)
                .containsExactly("email", "status", "totalReports");
        assertThat(search.filters().getFirst().value()).isEqualTo("ada@joutio");
        assertThat(search.sorts().getFirst().property()).isEqualTo("createdAt");
        verify(players, never()).suggestions(anyString(), anyInt());
    }

    @Test
    void an_account_id_designates_it_exactly() {
        service.users(new AdminUsersScreenRequest(ADA_ID, null, null, null, null)).join();

        FilterRequest selection = searched().filters().getFirst();
        assertThat(selection.property()).isEqualTo("userId");
        assertThat(selection.operator()).isEqualTo(FilterOperator.EQUALS);
    }

    @Test
    void the_report_queue_counts_every_report_and_orders_by_open_reports_on_demand() {
        service.reports(new AdminUserReportsScreenRequest(UserReportQueue.ALL, true, UserReportSort.MOST_REPORTS,
                null, null)).join();

        SearchRequest search = searched();
        assertThat(search.filters()).extracting(FilterRequest::property).containsExactly("totalReports", "status");
        assertThat(search.sorts().getFirst().property()).isEqualTo("openReports");
    }

    private SearchRequest searched() {
        ArgumentCaptor<SearchRequest> search = ArgumentCaptor.forClass(SearchRequest.class);
        verify(accounts).adminUsers(search.capture());
        return search.getValue();
    }

    private static AdminUser account(String userId) {
        return new AdminUser(new UserIdentifier(userId), new EmailAddress("ada@joutio.com"), AccountStatus.ACTIVE,
                null, NOW, false, 0, 0, null);
    }
}
