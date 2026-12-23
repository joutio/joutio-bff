package com.joutio.bff.screen.streak;

import com.joutio.bff.screen.shared.MicahRewardItem;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.ProgressionReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.player.domain.query.PlayerLocker;
import com.joutio.progression.domain.query.Activity;
import com.joutio.progression.domain.query.BadgeCollection;
import com.joutio.progression.domain.query.PlayerRewards;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.concurrent.CompletableFuture;

/** Lit la Série en parallèle : l'activité de la fenêtre, les badges et les récompenses chez progression, le casier. */
@Service
public class StreakService {

    private final PlayerReads players;
    private final ProgressionReads progression;
    private final Clock clock;

    public StreakService(PlayerReads players, ProgressionReads progression, Clock clock) {
        this.players = players;
        this.progression = progression;
        this.clock = clock;
    }

    public CompletableFuture<StreakScreen> screen(UserIdentifier playerId, StreakScreenRequest request) {
        ActivityWindow window = ActivityWindow.of(request.from(), request.to(), LocalDate.now(clock));
        CompletableFuture<Activity> activity = progression.activity(playerId, window.from(), window.to());
        CompletableFuture<BadgeCollection> badges = progression.badges(playerId.value());
        CompletableFuture<PlayerRewards> rewards = progression.rewards(playerId);
        CompletableFuture<PlayerLocker> locker = players.locker(playerId);
        return CompletableFuture.allOf(activity, badges, rewards, locker).thenApply(_ -> StreakScreen.of(
                window,
                activity.join(),
                MicahRewardItem.of(badges.join(), rewards.join(), locker.join())));
    }
}
