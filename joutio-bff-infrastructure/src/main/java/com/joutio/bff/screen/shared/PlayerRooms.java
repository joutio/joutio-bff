package com.joutio.bff.screen.shared;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomParticipant;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Les salons pas encore lancés d'un joueur, tels que les écrans les montrent. Les salons de l'appariement public et de
 * l'entraînement n'y figurent pas : un écran ne les liste pas.
 *
 * @param challengeRooms salons d'un défi accepté (ou d'une revanche) qui attendent leurs joueurs
 * @param sharedRooms    salons partagés par lien qui attendent leurs joueurs
 */
public record PlayerRooms(UserIdentifier playerId, List<Room> challengeRooms, List<Room> sharedRooms) {

    public PlayerRooms {
        challengeRooms = List.copyOf(challengeRooms);
        sharedRooms = List.copyOf(sharedRooms);
    }

    /** Les salons en attente parmi les salles en cours du joueur, telles que matchmaking les sert. */
    public static PlayerRooms of(UserIdentifier playerId, List<Room> rooms) {
        List<Room> waiting = rooms.stream()
                .filter(room -> room.status() == RoomStatus.WAITING_PLAYERS)
                .toList();
        List<Room> challengeRooms = waiting.stream().filter(room -> room.origin().fromChallenge()).toList();
        List<Room> sharedRooms = waiting.stream().filter(room -> room.origin() == RoomOrigin.SHARED).toList();
        return new PlayerRooms(playerId, challengeRooms, sharedRooms);
    }

    /** Tous les salons en attente : ceux d'un défi, puis les salons partagés. */
    public List<Room> all() {
        return Stream.concat(challengeRooms.stream(), sharedRooms.stream()).toList();
    }

    /** L'autre joueur du salon, absent d'un salon partagé que personne n'a encore rejoint. */
    public Optional<String> opponentOf(Room room) {
        return room.participants().stream()
                .map(RoomParticipant::playerId)
                .map(PlayerIdentifier::value)
                .filter(id -> !id.equals(playerId.value()))
                .findFirst();
    }
}
