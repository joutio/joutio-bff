package com.joutio.bff.player.domain.port.out;

import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerFollow;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.player.domain.query.PlayerTopicFollow;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Les joueurs, tels que player les sert ; {@code null} pour un joueur inconnu. */
@SecondaryPort
public interface PlayerProfilePort {

    CompletableFuture<PlayerProfile> profile(PlayerIdentifier playerId);

    CompletableFuture<PlayerSettings> settings(PlayerIdentifier playerId);

    /** Les derniers abonnements du joueur, au plus {@code limit}, du plus récent au plus ancien. */
    CompletableFuture<List<PlayerFollow>> follows(PlayerIdentifier followerId, int limit);

    /** Les suivis de sujets en cours du joueur. */
    CompletableFuture<List<PlayerTopicFollow>> followedTopics(PlayerIdentifier playerId);

    /** Les joueurs dont le pseudonyme correspond au texte, au plus {@code limit}. */
    CompletableFuture<List<PlayerProfile>> suggestions(String text, int limit);

    /** Les joueurs en relation de blocage avec lui, dans un sens ou dans l'autre. */
    CompletableFuture<List<PlayerIdentifier>> blockRelations(PlayerIdentifier playerId);
}
