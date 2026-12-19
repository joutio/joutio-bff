package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import java.time.Instant;
import com.joutio.bff.leaderboard.domain.model.LeaderboardHorizon;
import com.joutio.bff.leaderboard.domain.model.LeaderboardScope;
import com.joutio.bff.leaderboard.domain.model.ReadTopicLeaderboardQuery;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.leaderboard.domain.identifier.PlayerIdentifier;
import com.joutio.leaderboard.domain.identifier.TopicIdentifier;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Paramètres de {@code topic-leaderboard} : {@code month} ({@code AAAA-MM}), le mois d'un classement mensuel, le mois
 * courant (UTC) s'il est absent.
 */
public record ReadTopicLeaderboardRequest(@NotBlank String topicId,
                                          @Nullable LeaderboardHorizon period,
                                          @Nullable @Pattern(regexp = "\\d{4}-(0[1-9]|1[0-2])") String month,
                                          @Nullable LeaderboardScope scope,
                                          @Nullable @Min(0) Integer page,
                                          @Nullable @Min(1) @Max(100) Integer size) {

    /** Le classement demandé ; la portée sera résolue pour le lecteur. */
    public ReadTopicLeaderboardQuery toQuery(SessionPlayer player, Instant at) {
        return ReadTopicLeaderboardQuery.of(
                new TopicIdentifier(topicId),
                period,
                month,
                scope,
                page,
                size,
                new PlayerIdentifier(player.userId().value()),
                at);
    }
}
