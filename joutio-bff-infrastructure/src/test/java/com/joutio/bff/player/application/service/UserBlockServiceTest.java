package com.joutio.bff.player.application.service;

import com.joutio.bff.player.FakePlayerProfileSnapshotPort;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletionException;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserBlockServiceTest {

    private static final PlayerIdentifier ME = new PlayerIdentifier("me");
    private static final PlayerIdentifier OTHER = new PlayerIdentifier("other");

    private final FakePlayerProfileSnapshotPort profiles = new FakePlayerProfileSnapshotPort();
    private final UserBlockService service = new UserBlockService(profiles);

    @Test
    void a_player_in_a_block_relation_is_refused() {
        profiles.blockRelations.add(OTHER);

        assertThatThrownBy(() -> service.requireNotBlocked(ME, OTHER).join())
                .isInstanceOf(CompletionException.class)
                .cause().is(problem(BffError.PLAYER_UNAVAILABLE));
    }

    @Test
    void other_players_pass() {
        profiles.blockRelations.add(new PlayerIdentifier("someone-else"));

        assertThatCode(() -> service.requireNotBlocked(ME, OTHER).join()).doesNotThrowAnyException();
    }
}
