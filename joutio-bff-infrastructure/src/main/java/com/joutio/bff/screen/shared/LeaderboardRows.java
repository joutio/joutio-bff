package com.joutio.bff.screen.shared;

import com.joutio.bff.upstream.PlayerReads;
import com.joutio.leaderboard.domain.query.LeaderboardRank;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Lit les lignes d'un classement : les profils de ses joueurs, en un lot. */
@Component
public class LeaderboardRows {

    private final PlayerReads players;

    public LeaderboardRows(PlayerReads players) {
        this.players = players;
    }

    /** Les lignes de ces rangs, dans leur ordre ; un joueur sans profil est omis. */
    public CompletableFuture<List<LeaderboardRowItem>> of(List<LeaderboardRank> ranks) {
        List<String> playerIds = ranks.stream().map(rank -> rank.entry().playerId().value()).toList();
        return players.profiles(playerIds).thenApply(profiles -> {
            Map<String, PlayerCard> cards = PlayerCard.byId(profiles);
            List<LeaderboardRowItem> rows = new ArrayList<>();
            for (LeaderboardRank rank : ranks) {
                PlayerCard card = cards.get(rank.entry().playerId().value());
                if (card != null) {
                    rows.add(new LeaderboardRowItem(rank.rank(), card, rank.entry().xp().value()));
                }
            }
            return List.copyOf(rows);
        });
    }
}
