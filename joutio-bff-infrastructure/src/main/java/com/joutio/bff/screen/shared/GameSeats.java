package com.joutio.bff.screen.shared;

import com.joutio.game.domain.exception.GameProblems;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.GameParticipant;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Une partie vue par l'un de ses joueurs : sa place et celle de son adversaire. */
public record GameSeats(GameParticipant me, GameParticipant opponent) {

    /** Les places de la partie vues par {@code readerId}, absentes s'il n'y joue pas. */
    public static Optional<GameSeats> of(Game game, UserIdentifier readerId) {
        List<GameParticipant> participants = game.participants();
        return participants.stream()
                .filter(participant -> participant.playerId().value().equals(readerId.value()))
                .findFirst()
                .map(me -> new GameSeats(me, participants.stream()
                        .filter(participant -> participant != me)
                        .findFirst()
                        .orElseThrow()));
    }

    /**
     * Les places de la partie vues par {@code readerId} ; une partie inconnue (pas encore projetée), ou qu'il ne joue
     * pas, est refusée ({@code urn:joutio:game:notFound}).
     */
    public static GameSeats required(@Nullable Game game, GameIdentifier gameId, UserIdentifier readerId) {
        if (game == null) {
            throw new GameProblems.GameNotFoundProblem(gameId);
        }
        return of(game, readerId).orElseThrow(() -> new GameProblems.GameNotFoundProblem(gameId));
    }

    /** Les deux joueurs, le lecteur d'abord. */
    public List<String> playerIds() {
        return List.of(me.playerId().value(), opponent.playerId().value());
    }

    /** Le bot, s'il est l'adversaire. */
    public Set<String> botIds() {
        return List.of(me, opponent).stream()
                .filter(participant -> participant.type() == PlayerType.BOT)
                .map(participant -> participant.playerId().value())
                .collect(Collectors.toUnmodifiableSet());
    }

    /** Vrai pour un entraînement contre le bot. */
    public boolean training() {
        return opponent.type() == PlayerType.BOT;
    }
}
