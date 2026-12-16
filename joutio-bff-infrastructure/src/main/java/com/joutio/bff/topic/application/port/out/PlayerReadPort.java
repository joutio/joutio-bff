package com.joutio.bff.topic.application.port.out;

import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerTopicFollow;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Les joueurs, tels que player les sert, pour la recherche et la navigation des sujets. */
@SecondaryPort
public interface PlayerReadPort {

    /** Les joueurs dont le pseudonyme correspond au texte, au plus {@code limit}. */
    CompletableFuture<List<PlayerProfile>> suggestions(String text, int limit);

    /** Les suivis de sujets en cours du joueur. */
    CompletableFuture<List<PlayerTopicFollow>> followedTopics(PlayerIdentifier playerId);
}
