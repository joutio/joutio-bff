package com.joutio.bff.room.application.aggregate;

import com.joutio.bff.room.domain.command.EnterRoomCommand;
import com.joutio.bff.room.domain.model.EnteredRoom;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.exception.RoomProblems;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import org.jmolecules.ddd.types.AggregateRoot;

import java.util.Optional;
import java.util.Set;

/**
 * Un joueur qui entre dans une salle : il juge l'entrée ({@code handle}) et rend la commande d'entrée de matchmaking,
 * qui porte son instantané. La salle doit exister, son sujet être jouable tant que la partie n'est pas lancée, et un
 * salon partagé n'accueille pas un joueur en relation de blocage avec son initiateur (refus générique). Une salle
 * nominative a été jugée à sa création. Son état est chargé pour l'entrée, chez leurs propriétaires : la salle
 * (matchmaking), son sujet (theme), les joueurs en relation de blocage avec lui (player) et son instantané (player,
 * progression ; vide sans profil). Il n'est pas enregistré.
 */
public final class RoomEntrant implements AggregateRoot<RoomEntrant, PlayerIdentifier> {

    private final PlayerIdentifier id;
    private final Optional<EnteredRoom> room;
    private final Set<PlayerIdentifier> blockRelations;
    private final Optional<PlayerSnapshot> snapshot;

    private RoomEntrant(PlayerIdentifier id,
                        Optional<EnteredRoom> room,
                        Set<PlayerIdentifier> blockRelations,
                        Optional<PlayerSnapshot> snapshot) {
        this.id = id;
        this.room = room;
        this.blockRelations = Set.copyOf(blockRelations);
        this.snapshot = snapshot;
    }

    /** Le joueur et la salle où il entre, lus chez leurs propriétaires ; sans salle, rien d'autre n'est lu. */
    public static RoomEntrant restore(PlayerIdentifier id,
                                      Optional<EnteredRoom> room,
                                      Set<PlayerIdentifier> blockRelations,
                                      Optional<PlayerSnapshot> snapshot) {
        return new RoomEntrant(id, room, blockRelations, snapshot);
    }

    /**
     * Entrée dans la salle : elle existe, son sujet est jouable (sauf partie lancée), aucun blocage avec celui qui a
     * partagé le salon, et le joueur a un profil, dont l'instantané part dans la commande, datée de l'entrée.
     */
    public RoomCommand.EnterRoomCommand handle(EnterRoomCommand command) {
        EnteredRoom entered = room.orElseThrow(() -> new RoomProblems.RoomNotFoundProblem(command.roomId()));
        entered.requirePlayable();
        if (entered.sharedBySomeoneElse(id) && blockRelations.contains(entered.initiatorId())) {
            throw BffError.PLAYER_UNAVAILABLE.problem().with("userId", entered.initiatorId().value());
        }
        PlayerSnapshot entrant = snapshot.orElseThrow(() ->
                BffError.PLAYER_NOT_FOUND.problem().with("playerId", id.value()));
        return new RoomCommand.EnterRoomCommand(entered.roomId(), id, entrant, command.enteredAt());
    }

    @Override
    public PlayerIdentifier getId() {
        return id;
    }
}
