package com.joutio.bff.room.infrastructure.out.websocket;

import com.joutio.bff.room.application.port.out.RoomRefusalPort;
import com.joutio.bff.room.domain.model.RoomRefusal;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/**
 * Le refus d'entrée dans une salle, poussé au joueur sur {@code /user/queue/room-presence} :
 * {@code {"roomId", "problem": {"type", "title", "detail"}}}.
 */
@Component
@SecondaryAdapter
public class RoomRefusalAdapter implements RoomRefusalPort {

    static final String QUEUE = "/queue/room-presence";

    private final SimpMessagingTemplate messagingTemplate;

    public RoomRefusalAdapter(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    @Override
    public void refuse(RoomIdentifier roomId, PlayerIdentifier playerId, RoomRefusal refusal) {
        Refusal body = new Refusal(roomId.value(), refusal);
        messagingTemplate.convertAndSendToUser(playerId.value(), QUEUE, body);
    }

    /** Le corps poussé au joueur. */
    record Refusal(String roomId, RoomRefusal problem) {
    }
}
