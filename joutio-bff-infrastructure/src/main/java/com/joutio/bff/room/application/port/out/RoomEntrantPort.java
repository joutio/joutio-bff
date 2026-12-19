package com.joutio.bff.room.application.port.out;

import com.joutio.bff.room.application.aggregate.RoomEntrant;
import com.joutio.bff.room.domain.command.EnterRoomCommand;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** Le joueur qui entre dans une salle, chargé chez les propriétaires de ses données pour juger l'entrée. */
@SecondaryPort
public interface RoomEntrantPort {

    /**
     * Le joueur et la salle où il entre : la salle (vide si matchmaking ne la connaît pas, et rien d'autre n'est lu),
     * son sujet, les joueurs en relation de blocage avec lui et son instantané (pseudonyme, langue, XP du sujet, Elo ;
     * vide sans profil), lectures faites en parallèle une fois la salle lue. Une progression absente ne bloque pas
     * l'entrée : Elo absent et XP de sujet 0.
     */
    CompletableFuture<RoomEntrant> entrant(EnterRoomCommand command);
}
