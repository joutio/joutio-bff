package com.joutio.bff.screen.shared;

import com.joutio.microservice.core.domain.model.search.FilterOperator;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.PageRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import org.junit.jupiter.api.Test;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static org.assertj.core.api.Assertions.assertThat;

/** Les recherches de défis que les écrans envoient à matchmaking. */
class ChallengeSearchesTest {

    private static final FilterRequest PENDING = new FilterRequest("status", FilterOperator.EQUALS, "PENDING", null, null);

    @Test
    void the_received_challenges_are_the_pending_ones_the_player_is_challenged_to_at_the_page_asked() {
        SearchRequest received = ChallengeSearches.received(ME, new PageRequest(2, 10));

        assertThat(received.filters()).containsExactly(
                new FilterRequest("opponentId", FilterOperator.EQUALS, "me", null, null), PENDING);
        assertThat(received.page()).isEqualTo(new PageRequest(2, 10));
    }

    @Test
    void the_sent_challenges_fit_in_one_page_sized_by_the_highest_plan_cap() {
        SearchRequest sent = ChallengeSearches.sent(ME);

        assertThat(sent.filters()).containsExactly(
                new FilterRequest("challengerId", FilterOperator.EQUALS, "me", null, null), PENDING);
        assertThat(sent.page()).isEqualTo(new PageRequest(0, 20));
    }

    @Test
    void the_accepted_challenges_are_read_from_both_sides_until_their_purge() {
        SearchRequest received = ChallengeSearches.acceptedReceived(ME);
        SearchRequest sent = ChallengeSearches.acceptedSent(ME);

        assertThat(received.filters()).first()
                .isEqualTo(new FilterRequest("opponentId", FilterOperator.EQUALS, "me", null, null));
        assertThat(sent.filters()).first()
                .isEqualTo(new FilterRequest("challengerId", FilterOperator.EQUALS, "me", null, null));
        assertThat(received.filters().getLast().operator()).isEqualTo(FilterOperator.IN);
        assertThat(received.filters().getLast().property()).isEqualTo("status");
    }

    @Test
    void the_latest_rematch_is_the_newest_received_challenge_with_a_source_game() {
        SearchRequest rematch = ChallengeSearches.latestRematch(ME);

        assertThat(rematch.filters()).contains(new FilterRequest("sourceGameId", FilterOperator.NOT_BLANK, null, null, null));
        assertThat(rematch.sorts()).singleElement().satisfies(sort -> assertThat(sort.property()).isEqualTo("createdAt"));
        assertThat(rematch.page()).isEqualTo(new PageRequest(0, 1));
    }
}
