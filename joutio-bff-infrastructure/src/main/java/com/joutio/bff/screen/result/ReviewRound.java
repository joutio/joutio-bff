package com.joutio.bff.screen.result;

import com.joutio.bff.screen.shared.AnswerView;
import com.joutio.bff.screen.shared.QuestionView;
import com.joutio.game.domain.identifier.ParticipantIdentifier;
import com.joutio.game.domain.model.Choice;
import com.joutio.game.domain.query.GameRound;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.jspecify.annotations.Nullable;

/**
 * Une manche close dans la revue du résultat, vue par le lecteur.
 *
 * @param round          numéro de la manche, de 1 à 7
 * @param bonus          manche dont les points comptent double
 * @param myAnswer       la réponse du lecteur, {@code null} s'il n'en a laissé aucune (abandon en cours de manche)
 * @param opponentAnswer la réponse de l'adversaire, {@code null} de même
 */
public record ReviewRound(int round,
                          boolean bonus,
                          QuestionView question,
                          Choice correctAnswer,
                          @Nullable AnswerView myAnswer,
                          @Nullable AnswerView opponentAnswer) {

    public static ReviewRound of(GameRound round, ParticipantIdentifier me, ParticipantIdentifier opponent,
                                 Language language) {
        return new ReviewRound(round.round().number(), round.round().isBonus(), QuestionView.of(round, language),
                round.correctAnswer(), answerOf(round, me), answerOf(round, opponent));
    }

    private static @Nullable AnswerView answerOf(GameRound round, ParticipantIdentifier participantId) {
        return round.answers().stream()
                .filter(answer -> answer.participantId() == participantId)
                .findFirst()
                .map(answer -> AnswerView.of(answer, round))
                .orElse(null);
    }
}
