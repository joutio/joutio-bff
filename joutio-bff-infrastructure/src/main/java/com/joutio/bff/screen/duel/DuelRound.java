package com.joutio.bff.screen.duel;

import com.joutio.bff.screen.shared.AnswerView;
import com.joutio.bff.screen.shared.QuestionView;
import com.joutio.game.domain.identifier.ParticipantIdentifier;
import com.joutio.game.domain.model.Choice;
import com.joutio.game.domain.model.RoundStatus;
import com.joutio.game.domain.query.GameRound;
import com.joutio.game.domain.query.RoundAnswer;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Optional;

/**
 * Une manche vue par le lecteur : la question n'apparaît qu'à son affichage, la bonne réponse et le choix de
 * l'adversaire qu'à la clôture de la manche. Le verdict de chaque joueur (justesse, points) est connu dès sa réponse :
 * scores et jauges changent aussitôt, le choix adverse reste caché.
 *
 * @param round            numéro de la manche, de 1 à 7
 * @param bonus            manche dont les points comptent double
 * @param question         {@code null} tant que la manche n'est pas affichée
 * @param correctAnswer    {@code null} avant la clôture
 * @param myAnswer         la réponse du lecteur dès qu'il a répondu, {@code null} sinon
 * @param opponentAnswer   la réponse de l'adversaire dès qu'il a répondu, son choix masqué ({@code null}) avant la
 *                         clôture
 */
public record DuelRound(int round,
                        boolean bonus,
                        RoundStatus status,
                        @Nullable Instant shownAt,
                        @Nullable Instant revealAt,
                        @Nullable Instant revealedAt,
                        @Nullable Instant answerDeadlineAt,
                        @Nullable Instant closedAt,
                        @Nullable Instant nextRoundAt,
                        @Nullable QuestionView question,
                        @Nullable Choice correctAnswer,
                        @Nullable AnswerView myAnswer,
                        @Nullable AnswerView opponentAnswer) {

    public static DuelRound of(GameRound round, ParticipantIdentifier me, ParticipantIdentifier opponent,
                               Language language) {
        Optional<RoundAnswer> mine = answerOf(round, me);
        Optional<RoundAnswer> theirs = answerOf(round, opponent);
        boolean closed = round.status() == RoundStatus.CLOSED;
        QuestionView question = null;
        if (round.status() != RoundStatus.CREATED) {
            question = QuestionView.of(round, language);
        }
        return new DuelRound(
                round.round().number(),
                round.round().isBonus(),
                round.status(),
                round.shownAt(),
                round.revealAt(),
                round.revealedAt(),
                round.answerDeadlineAt(),
                round.closedAt(),
                round.nextRoundAt(),
                question,
                closed ? round.correctAnswer() : null,
                mine.map(answer -> AnswerView.of(answer, round)).orElse(null),
                theirs.map(answer -> closed ? AnswerView.of(answer, round) : AnswerView.verdictOf(answer, round))
                        .orElse(null));
    }

    private static Optional<RoundAnswer> answerOf(GameRound round, ParticipantIdentifier participantId) {
        return round.answers().stream().filter(answer -> answer.participantId() == participantId).findFirst();
    }
}
