package com.joutio.bff.leaderboard.domain.model;

import com.joutio.leaderboard.domain.identifier.PlayerIdentifier;
import com.joutio.leaderboard.domain.identifier.TopicIdentifier;
import com.joutio.leaderboard.domain.model.LeaderboardPeriod;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.YearMonth;
import java.util.Objects;

/**
 * Le classement d'un sujet demandé par un lecteur ({@code topic-leaderboard}) : depuis toujours et monde par défaut, 25
 * lignes par page ; un classement mensuel sans mois est celui du mois courant (UTC).
 *
 * @param selection le classement, la portée restant à résoudre pour le lecteur
 * @param readerId  le lecteur, dont le rang est lu avec la page
 */
public record ReadTopicLeaderboardQuery(TopicLeaderboardSelection selection, PlayerIdentifier readerId)
        implements ValueObject {

    private static final int DEFAULT_SIZE = 25;

    /**
     * Le classement demandé ; {@code month} ({@code AAAA-MM}) n'a de sens que pour un classement mensuel, le mois de
     * {@code at} sans mois.
     */
    public static ReadTopicLeaderboardQuery of(TopicIdentifier topicId,
                                               @Nullable LeaderboardHorizon horizon,
                                               @Nullable String month,
                                               @Nullable LeaderboardScope scope,
                                               @Nullable Integer page,
                                               @Nullable Integer size,
                                               PlayerIdentifier readerId,
                                               Instant at) {
        TopicLeaderboardSelection selection = new TopicLeaderboardSelection(
                topicId,
                period(horizon, month, at),
                Objects.requireNonNullElse(scope, LeaderboardScope.WORLD),
                Objects.requireNonNullElse(page, 0),
                Objects.requireNonNullElse(size, DEFAULT_SIZE));
        return new ReadTopicLeaderboardQuery(selection, readerId);
    }

    private static LeaderboardPeriod period(@Nullable LeaderboardHorizon horizon, @Nullable String month, Instant at) {
        if (horizon != LeaderboardHorizon.MONTHLY) {
            return LeaderboardPeriod.allTime();
        }
        if (month == null) {
            return LeaderboardPeriod.monthOf(at);
        }
        return LeaderboardPeriod.of(YearMonth.parse(month));
    }
}
