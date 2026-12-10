package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.PlayerReads;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.model.DisabledCategories;
import com.joutio.notification.domain.query.NotificationPreferences;
import java.util.Set;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class NotificationControllerTest {

    private static final String USER_ID = "user-1";

    private final PlayerReads reads = mock(PlayerReads.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new NotificationController(reads)).build();
        TestSecurity.authenticate(USER_ID);
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void list_relays_the_page_of_the_connected_player() throws Exception {
        when(reads.notifications(USER_ID, true, 0, 20)).thenReturn(
                CompletableFuture.completedFuture(new SearchResponse<>(List.of(), 0, 20, 0, 0, List.of(), true, true, true)));

        MvcResult result = mockMvc.perform(get("/api/notifications").param("unread", "true"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result)).andExpect(status().isOk());
        verify(reads).notifications(USER_ID, true, 0, 20);
    }

    @Test
    void preferences_are_those_of_the_connected_player() throws Exception {
        when(reads.notificationPreferences(USER_ID)).thenReturn(CompletableFuture.completedFuture(new NotificationPreferences(
                new PlayerIdentifier(USER_ID), new DisabledCategories(Set.of()), 1)));

        MvcResult result = mockMvc.perform(get("/api/notification-preferences"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result)).andExpect(status().isOk());
        verify(reads).notificationPreferences(USER_ID);
    }
}
