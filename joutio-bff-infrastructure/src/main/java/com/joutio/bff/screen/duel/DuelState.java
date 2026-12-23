package com.joutio.bff.screen.duel;

import com.joutio.bff.screen.shared.GameSeats;
import com.joutio.game.domain.identifier.PlayerIdentifier;
import com.joutio.game.domain.model.CancelReason;
import com.joutio.game.domain.model.GameStatus;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.GameParticipant;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

/**
 * Ce qui bouge dans un duel, vu par le lecteur, poussé entier sur le canal de la partie à chaque changement. Assemblé
 * du seul record de game, sans autre lecture. Les scores sont ceux de game, à jour dès chaque réponse (verdicts
 * immédiats).
 *
 * @param winnerId    vainqueur, {@code null} avant la fin et pour un nul
 * @param forfeiterId joueur qui a abandonné, {@code null} sans abandon
 * @param version     séquence du dernier événement de la partie
 */
public record DuelState(GameStatus status,
                        @Nullable Instant startedAt,
                        @Nullable Instant firstRoundAt,
                        @Nullable Instant endedAt,
                        @Nullable String winnerId,
                        @Nullable String forfeiterId,
                        @Nullable CancelReason cancelReason,
                        int myScore,
                        int opponentScore,
                        List<DuelRound> rounds,
                        long version) {

    public static DuelState of(Game game, GameSeats seats, Language language) {
        GameParticipant me = seats.me();
        GameParticipant opponent = seats.opponent();
        return new DuelState(
                game.status(),
                game.startedAt(),
                game.firstRoundAt(),
                game.endedAt(),
                valueOf(game.winnerId()),
                valueOf(game.forfeiterId()),
                game.cancelReason(),
                me.score(),
                opponent.score(),
                game.rounds().stream()
                        .map(round -> DuelRound.of(round, me.participantId(), opponent.participantId(), language))
                        .toList(),
                game.version());
    }

    private static @Nullable String valueOf(@Nullable PlayerIdentifier playerId) {
        if (playerId == null) {
            return null;
        }
        return playerId.value();
    }
}
