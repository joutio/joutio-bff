package com.joutio.bff.screen.challenges;

import com.joutio.bff.screen.shared.ChallengeSearches;
import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.bff.upstream.MatchmakingReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.matchmaking.domain.model.ChallengeStatus;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.microservice.core.infrastructure.in.api.request.PageRequest;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.model.TopicCategory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.card;
import static com.joutio.bff.screen.ScreenFixtures.challenge;
import static com.joutio.bff.screen.ScreenFixtures.page;
import static com.joutio.bff.screen.ScreenFixtures.profile;
import static com.joutio.bff.screen.ScreenFixtures.room;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class ChallengesServiceTest {

    private final MatchmakingReads matchmaking = mock(MatchmakingReads.class);
    private final PlayerReads players = mock(PlayerReads.class);
    private final TopicReads topics = mock(TopicReads.class);
    private final ChallengesService challenges = new ChallengesService(matchmaking, players, topics);

    private final PageRequest firstPage = ScreenPages.of(null, null);

    @BeforeEach
    void setUp() {
        when(players.settings(ME)).thenReturn(completedFuture(PlayerSettings.defaults(new PlayerIdentifier("me"))));
        when(matchmaking.challenges(ChallengeSearches.received(ME, firstPage))).thenReturn(completedFuture(page(3,
                List.of(challenge("c1", "ada", "me", "t1", null, 2)))));
    }

    @Test
    void the_players_and_topics_shown_are_read_in_one_batch_each() {
        when(matchmaking.challenges(ChallengeSearches.sent(ME))).thenReturn(completedFuture(page(1,
                List.of(challenge("c2", "me", "bob", "t2", null, 1)))));
        when(matchmaking.challenges(ChallengeSearches.acceptedReceived(ME))).thenReturn(completedFuture(page(0,
                List.of())));
        when(matchmaking.challenges(ChallengeSearches.acceptedSent(ME))).thenReturn(completedFuture(page(1,
                List.of(challenge("c3", "me", "bob", "t2", null, 3).toBuilder()
                        .status(ChallengeStatus.ACCEPTED)
                        .build()))));
        when(matchmaking.rooms(ME)).thenReturn(completedFuture(List.of(
                room("r1", RoomOrigin.CHALLENGE, RoomStatus.WAITING_PLAYERS, "t1", "ada", "me"))));
        when(players.profiles(Set.of("ada", "bob"))).thenReturn(completedFuture(List.of(
                profile("ada", "Ada", false), profile("bob", "Bob", true))));
        when(topics.cardsByIds(Set.of("t1", "t2"))).thenReturn(completedFuture(List.of(
                card("t1", TopicCategory.HISTORY, "Histoire", null),
                card("t2", TopicCategory.SCIENCE, "Science", null))));

        ChallengesScreen screen = challenges.screen(ME, new ChallengesScreenRequest(null, null)).join();

        assertThat(screen.counts()).isEqualTo(new ChallengesScreen.Counts(3, 1, 1));
        assertThat(screen.challengeRooms().getFirst().opponent().pseudonym()).isEqualTo("Ada");
        assertThat(screen.accepted()).extracting(AcceptedChallengeItem::challengeId).containsExactly("c3");
    }
}
