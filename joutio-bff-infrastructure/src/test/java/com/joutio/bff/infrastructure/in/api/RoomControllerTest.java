package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.RoomService;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomParticipant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RoomControllerTest {

    private static final String USER_ID = "user-1";

    private final RoomService roomService = mock(RoomService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new RoomController(roomService))
                .setMessageConverters(TestJson.converter()).build();
        TestSecurity.authenticate(USER_ID);
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void the_rooms_of_the_current_player_are_served_as_records() throws Exception {
        Instant at = Instant.parse("2026-11-23T10:00:00Z");
        when(roomService.rooms(USER_ID)).thenReturn(CompletableFuture.completedFuture(List.of(new Room(
                new RoomIdentifier("room-1"),
                new TopicIdentifier("topic-1"),
                RoomOrigin.CHALLENGE,
                null,
                null,
                RoomStatus.INVITED,
                List.of(
                        new RoomParticipant(new PlayerIdentifier(USER_ID), RoomParticipantRole.INITIATOR, false, null),
                        new RoomParticipant(new PlayerIdentifier("user-2"), RoomParticipantRole.INVITEE, false, null)),
                null,
                at,
                at.plusSeconds(60),
                null,
                null,
                at,
                3))));

        MvcResult result = mockMvc.perform(get("/api/rooms"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].roomId").value("room-1"))
                .andExpect(jsonPath("$[0].status").value("INVITED"))
                .andExpect(jsonPath("$[0].version").value(3));
    }
}
