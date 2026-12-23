package com.joutio.bff.screen.shared;

import com.joutio.bff.upstream.PlayerReads;
import com.joutio.player.domain.query.PlayerPresence;
import com.joutio.player.domain.query.PlayerProfile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Lit les lignes de joueurs d'une liste : profils et présences, chacun en un lot, en parallèle. */
@Component
public class PlayerRows {

    private final PlayerReads players;

    public PlayerRows(PlayerReads players) {
        this.players = players;
    }

    /** Les lignes de ces joueurs, dans leur ordre ; un joueur sans profil est omis. */
    public CompletableFuture<List<PlayerRowItem>> of(List<String> playerIds) {
        CompletableFuture<List<PlayerProfile>> profiles = players.profiles(playerIds);
        CompletableFuture<List<PlayerPresence>> presences = players.presences(playerIds);
        return profiles.thenCombine(presences, (found, seen) -> PlayerRowItem.of(playerIds, found, seen));
    }
}
