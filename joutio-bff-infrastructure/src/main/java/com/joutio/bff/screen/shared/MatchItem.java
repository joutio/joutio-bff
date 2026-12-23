package com.joutio.bff.screen.shared;

import com.joutio.game.domain.identifier.PlayerIdentifier;
import com.joutio.game.domain.model.BotDifficulty;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.GameOutcome;
import com.joutio.game.domain.query.GameParticipant;
import com.joutio.progression.domain.query.GameXp;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Une partie d'un historique, vue d'un joueur : le sujet, l'adversaire, l'issue, les scores, et ce que la partie lui a
 * rapporté.
 *
 * @param topic         le sujet, {@code null} s'il n'existe plus
 * @param opponent      l'adversaire, humain ou bot ; {@code null} si son compte n'existe plus
 * @param botDifficulty niveau du bot, {@code null} contre un humain
 * @param xp            XP gagnée, {@code null} sans récompense comptée (entraînement, partie annulée)
 * @param ratingChange  variation d'Elo, {@code null} si le duel n'est pas classé
 */
public record MatchItem(String gameId,
                        @Nullable TopicItem topic,
                        @Nullable PlayerCard opponent,
                        PlayerType opponentType,
                        @Nullable BotDifficulty botDifficulty,
                        GameOutcome outcome,
                        int score,
                        int opponentScore,
                        @Nullable Integer xp,
                        @Nullable Integer ratingChange,
                        Instant playedAt) {

    /** La partie vue de {@code viewerId}, qui y a joué. */
    public static MatchItem of(Game game,
                               PlayerIdentifier viewerId,
                               @Nullable TopicItem topic,
                               @Nullable PlayerCard opponent,
                               @Nullable GameXp reward) {
        GameParticipant me = game.participants().stream()
                .filter(participant -> participant.playerId().equals(viewerId))
                .findFirst()
                .orElseThrow();
        GameParticipant other = opponentOf(game, viewerId);
        Integer xp = null;
        Integer ratingChange = null;
        if (reward != null) {
            xp = reward.xp().value();
            if (reward.rated()) {
                ratingChange = reward.ratingChange().value();
            }
        }
        Instant playedAt = game.endedAt();
        if (playedAt == null) {
            playedAt = game.createdAt();
        }
        return new MatchItem(
                game.gameId().value(),
                topic,
                opponent,
                other.type(),
                game.botDifficulty(),
                game.outcomeFor(viewerId),
                me.score(),
                other.score(),
                xp,
                ratingChange,
                playedAt);
    }

    /** L'adversaire de {@code viewerId} dans la partie. */
    public static GameParticipant opponentOf(Game game, PlayerIdentifier viewerId) {
        return game.participants().stream()
                .filter(participant -> !participant.playerId().equals(viewerId))
                .findFirst()
                .orElseThrow();
    }
}
