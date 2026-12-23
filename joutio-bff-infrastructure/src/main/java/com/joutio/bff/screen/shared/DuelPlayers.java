package com.joutio.bff.screen.shared;

import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.ProgressionReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.progression.domain.query.DuelProgress;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lit les joueurs d'un duel tels que ses écrans les montrent : leurs profils en un lot, et le bilan des duels de
 * chaque humain en parallèle (deux joueurs au plus). Un joueur sans profil (copie pas encore écrite) est absent.
 */
@Component
public class DuelPlayers {

    private final PlayerReads players;
    private final ProgressionReads progression;

    public DuelPlayers(PlayerReads players, ProgressionReads progression) {
        this.players = players;
        this.progression = progression;
    }

    /** Les cartes de ces joueurs, par identifiant ; {@code bots} désigne ceux qui sont le bot. */
    public CompletableFuture<Map<String, DuelPlayerCard>> cards(Collection<String> playerIds, Set<String> bots) {
        return players(playerIds, bots).thenApply(byId -> byId.entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> entry.getValue().card())));
    }

    /** Ces joueurs avec le titre qu'ils portent, par identifiant ; {@code bots} désigne ceux qui sont le bot. */
    public CompletableFuture<Map<String, DuelPlayer>> players(Collection<String> playerIds, Set<String> bots) {
        List<String> humans = playerIds.stream().distinct().filter(id -> !bots.contains(id)).toList();
        CompletableFuture<List<PlayerProfile>> profiles = players.profiles(playerIds);
        Map<String, CompletableFuture<DuelProgress>> duels = humans.stream().collect(Collectors.toUnmodifiableMap(
                Function.identity(), id -> progression.duel(new UserIdentifier(id))));
        CompletableFuture<?>[] reads = duels.values().toArray(CompletableFuture[]::new);
        return CompletableFuture.allOf(profiles, CompletableFuture.allOf(reads)).thenApply(_ -> profiles.join()
                .stream()
                .map(profile -> {
                    String id = profile.playerId().value();
                    if (bots.contains(id)) {
                        return new DuelPlayer(DuelPlayerCard.bot(profile), null);
                    }
                    return new DuelPlayer(DuelPlayerCard.human(profile, duels.get(id).join()), profile.equippedTitle());
                })
                .collect(Collectors.toUnmodifiableMap(player -> player.card().playerId(), Function.identity())));
    }
}
