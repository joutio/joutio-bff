package com.joutio.bff.room.domain.model;

import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.List;

/** La partie d'origine d'une revanche, telle que game la sert : ses places. */
public record RematchSource(GameIdentifier gameId, List<GameSeat> seats) implements ValueObject {

    public RematchSource {
        seats = List.copyOf(seats);
    }

    /** Le joueur a une place dans la partie. */
    public boolean seated(PlayerIdentifier playerId) {
        return seats.stream().anyMatch(seat -> seat.playerId().equals(playerId));
    }

    /** Le bot a joué la partie. */
    public boolean againstBot() {
        return seats.stream().anyMatch(GameSeat::bot);
    }
}
