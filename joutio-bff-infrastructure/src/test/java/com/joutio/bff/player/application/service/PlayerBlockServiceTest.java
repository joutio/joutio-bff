package com.joutio.bff.player.application.service;

import com.joutio.bff.player.application.port.out.PlayerBlockPort;
import com.joutio.bff.player.domain.model.BlockRelations;
import com.joutio.bff.player.domain.model.CheckPlayerBlockQuery;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PlayerBlockServiceTest {

    private static final PlayerIdentifier ME = new PlayerIdentifier("me");
    private static final PlayerIdentifier OTHER = new PlayerIdentifier("other");

    private final Set<PlayerIdentifier> blockRelations = new HashSet<>();
    private final PlayerBlockPort blocks = playerId -> CompletableFuture.completedFuture(new BlockRelations(blockRelations));
    private final PlayerBlockService service = new PlayerBlockService(blocks);

    @Test
    void a_player_in_a_block_relation_is_refused() {
        blockRelations.add(OTHER);

        assertThatThrownBy(() -> service.requireNotBlocked(new CheckPlayerBlockQuery(ME, OTHER)).join())
                .isInstanceOf(CompletionException.class)
                .cause().is(problem(BffError.PLAYER_UNAVAILABLE));
    }

    @Test
    void other_players_pass() {
        blockRelations.add(new PlayerIdentifier("someone-else"));

        assertThatCode(() -> service.requireNotBlocked(new CheckPlayerBlockQuery(ME, OTHER)).join()).doesNotThrowAnyException();
    }
}
