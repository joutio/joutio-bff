package com.joutio.bff.screen.shared;

import com.joutio.bff.upstream.PlayerReads;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.joutio.bff.screen.ScreenFixtures.profile;
import static com.joutio.bff.screen.ScreenFixtures.rank;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Les lignes d'un classement : rang et XP de leaderboard, carte du joueur de player, en un lot. */
class LeaderboardRowsTest {

    private final PlayerReads players = mock(PlayerReads.class);
    private final LeaderboardRows rows = new LeaderboardRows(players);

    @Test
    void each_rank_gets_its_player_card_and_a_player_without_profile_is_omitted() {
        when(players.profiles(List.of("ada", "gone", "bob"))).thenReturn(completedFuture(List.of(
                profile("bob", "Bob", false), profile("ada", "Ada", true))));

        List<LeaderboardRowItem> lines = rows.of(List.of(rank("t1", "ada", 900, 1), rank("t1", "gone", 800, 2),
                rank("t1", "bob", 700, 3))).join();

        assertThat(lines).extracting(LeaderboardRowItem::rank).containsExactly(1, 3);
        assertThat(lines.getFirst().player().pseudonym()).isEqualTo("Ada");
        assertThat(lines.getFirst().xp()).isEqualTo(900);
    }
}
