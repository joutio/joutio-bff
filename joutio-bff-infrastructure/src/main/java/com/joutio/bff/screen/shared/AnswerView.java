package com.joutio.bff.screen.shared;

import com.joutio.game.domain.model.Choice;
import com.joutio.game.domain.query.GameRound;
import com.joutio.game.domain.query.RoundAnswer;
import org.jspecify.annotations.Nullable;

/**
 * La réponse comptée d'un joueur à une manche.
 *
 * @param choice choix du joueur, {@code null} s'il n'a pas répondu avant l'échéance, ou s'il est masqué au lecteur
 *               (verdict de l'adversaire avant la clôture)
 * @param points points gagnés, vitesse comprise
 * @param timeMs temps retenu depuis la révélation des réponses
 */
public record AnswerView(@Nullable Choice choice, boolean correct, int points, long timeMs) {

    public static AnswerView of(RoundAnswer answer, GameRound round) {
        return new AnswerView(answer.choice(), answer.choice() == round.correctAnswer(), answer.points(),
                answer.timeMs());
    }

    /** Le verdict seul (justesse, points, temps), sans le choix : la réponse de l'adversaire avant la clôture. */
    public static AnswerView verdictOf(RoundAnswer answer, GameRound round) {
        return new AnswerView(null, answer.choice() == round.correctAnswer(), answer.points(), answer.timeMs());
    }
}
