package com.joutio.bff.room.infrastructure.out.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.joutio.bff.room.domain.model.RoomRefusal;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Le refus d'entrée garde le JSON du contrat sur {@code /user/queue/room-presence}. */
class RoomRefusalAdapterTest {

    private final SimpMessagingTemplate messaging = mock(SimpMessagingTemplate.class);
    private final RoomRefusalAdapter refusals = new RoomRefusalAdapter(messaging);

    @Test
    void the_refusal_is_pushed_to_the_player() throws Exception {
        refusals.refuse(
                new RoomIdentifier("r1"),
                new PlayerIdentifier("u1"),
                RoomRefusal.of(new IllegalStateException("Cette salle a déjà un second participant")));

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(messaging).convertAndSendToUser(eq("u1"), eq("/queue/room-presence"), payload.capture());
        assertThat(new ObjectMapper().writeValueAsString(payload.getValue())).isEqualTo("""
                {"roomId":"r1","problem":{"type":"urn:joutio:room:presenceFailed","title":"Présence indisponible",\
                "detail":"Cette salle a déjà un second participant"}}""");
    }
}
