package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.RoomService;
import com.joutio.matchmaking.domain.model.Room;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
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
        mockMvc = MockMvcBuilders.standaloneSetup(new RoomController(roomService)).build();
        TestSecurity.authenticate(USER_ID);
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void the_rooms_of_the_current_player_are_served_as_records() throws Exception {
        Instant at = Instant.parse("2026-11-23T10:00:00Z");
        when(roomService.rooms(USER_ID)).thenReturn(CompletableFuture.completedFuture(List.of(Room.builder()
                .roomId("room-1").topicId("topic-1").initiatorId(USER_ID).opponentId("user-2")
                .origin(RoomOrigin.CHALLENGE).status(RoomStatus.INVITED).createdAt(at).expiresAt(at.plusSeconds(60))
                .updatedAt(at).version(3).build())));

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
