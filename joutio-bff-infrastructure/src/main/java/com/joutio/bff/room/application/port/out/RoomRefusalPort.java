package com.joutio.bff.room.application.port.out;

import com.joutio.bff.room.domain.model.RoomRefusal;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Le refus d'entrée dans une salle, poussé au joueur. */
@SecondaryPort
public interface RoomRefusalPort {

    /** Pousse le refus (salle pleine, non invité, sujet indisponible, salle disparue). */
    void refuse(RoomIdentifier roomId, PlayerIdentifier playerId, RoomRefusal refusal);
}
