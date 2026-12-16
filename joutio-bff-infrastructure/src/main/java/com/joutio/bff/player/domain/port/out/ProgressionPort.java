package com.joutio.bff.player.domain.port.out;

import com.joutio.progression.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.identifier.TopicIdentifier;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.progression.domain.query.PlayerRewards;
import com.joutio.progression.domain.query.PlayerUnlocks;
import com.joutio.progression.domain.query.TopicProgress;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** La progression d'un joueur, telle que progression la sert ; {@code null} sans progression. */
@SecondaryPort
public interface ProgressionPort {

    CompletableFuture<DuelProgress> duelProgress(PlayerIdentifier playerId);

    CompletableFuture<TopicProgress> topicProgress(PlayerIdentifier playerId, TopicIdentifier topicId);

    CompletableFuture<PlayerRewards> rewards(PlayerIdentifier playerId);

    CompletableFuture<PlayerUnlocks> unlocks(PlayerIdentifier playerId);
}
