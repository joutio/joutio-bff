package com.joutio.bff.screen.avatar;

import com.joutio.bff.screen.shared.MicahRewardItem;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.ProgressionReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.player.domain.query.PlayerLocker;
import com.joutio.progression.domain.query.BadgeCollection;
import com.joutio.progression.domain.query.PlayerRewards;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

/** Lit l'éditeur d'avatar en parallèle : le casier chez player, les badges et les récompenses chez progression. */
@Service
public class AvatarService {

    private final PlayerReads players;
    private final ProgressionReads progression;

    public AvatarService(PlayerReads players, ProgressionReads progression) {
        this.players = players;
        this.progression = progression;
    }

    public CompletableFuture<AvatarScreen> screen(UserIdentifier playerId) {
        CompletableFuture<PlayerLocker> locker = players.locker(playerId);
        CompletableFuture<BadgeCollection> badges = progression.badges(playerId.value());
        CompletableFuture<PlayerRewards> rewards = progression.rewards(playerId);
        return CompletableFuture.allOf(locker, badges, rewards).thenApply(_ -> new AvatarScreen(
                locker.join(),
                MicahRewardItem.of(badges.join(), rewards.join(), locker.join())));
    }
}
