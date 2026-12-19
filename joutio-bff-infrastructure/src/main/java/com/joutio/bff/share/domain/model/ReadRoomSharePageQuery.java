package com.joutio.bff.share.domain.model;

import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** La page de partage d'un salon partagé. */
public record ReadRoomSharePageQuery(RoomIdentifier roomId) implements ValueObject {
}
