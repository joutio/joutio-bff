package com.joutio.bff.action.notification;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.shared.infrastructure.in.api.TestSecurity;
import com.joutio.notification.domain.command.NotificationCommand.DeleteAllNotificationsCommand;
import com.joutio.notification.domain.command.NotificationCommand.DeleteNotificationCommand;
import com.joutio.notification.domain.command.NotificationCommand.MarkAllNotificationsReadCommand;
import com.joutio.notification.domain.command.NotificationCommand.MarkNotificationReadCommand;
import com.joutio.notification.domain.command.NotificationPreferenceCommand.DisableNotificationCategoryCommand;
import com.joutio.notification.domain.command.NotificationPreferenceCommand.EnableNotificationCategoryCommand;
import com.joutio.notification.domain.command.PushDeviceCommand.RegisterPushDeviceCommand;
import com.joutio.notification.domain.command.PushDeviceCommand.UnregisterPushDeviceCommand;
import com.joutio.notification.domain.identifier.InstallationIdentifier;
import com.joutio.notification.domain.identifier.NotificationIdentifier;
import com.joutio.notification.domain.identifier.PlayerIdentifier;
import com.joutio.notification.domain.model.NotificationCategory;
import com.joutio.notification.domain.model.PushPlatform;
import com.joutio.notification.domain.model.PushToken;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** La boîte, les catégories et les appareils push : chaque action part à notification au nom du joueur connecté. */
class NotificationControllerTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("user-1");
    private static final String INSTALLATION = "0f8c2a4e-7b1d-4c9a";

    private final List<Object> sent = new ArrayList<>();
    private final CommandGateway commands = mock(CommandGateway.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        when(commands.send(any())).thenAnswer(invocation -> {
            sent.add(invocation.getArgument(0));
            return CompletableFuture.completedFuture(null);
        });
        mockMvc = MockMvcBuilders.standaloneSetup(new NotificationController(commands))
                .setCustomArgumentResolvers(TestSessions.resolver())
                .build();
        TestSecurity.authenticate("user-1");
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void reading_and_deleting_notifications_answer_204() throws Exception {
        perform204(put("/api/me/notifications/n1/read"));
        perform204(put("/api/me/notifications/read"));
        perform204(delete("/api/me/notifications/n1"));
        perform204(delete("/api/me/notifications"));

        assertThat(sent).containsExactly(
                new MarkNotificationReadCommand(new NotificationIdentifier("n1"), PLAYER),
                new MarkAllNotificationsReadCommand(PLAYER),
                new DeleteNotificationCommand(new NotificationIdentifier("n1"), PLAYER),
                new DeleteAllNotificationsCommand(PLAYER));
    }

    @Test
    void a_category_is_enabled_by_put_and_disabled_by_delete() throws Exception {
        perform204(put("/api/me/notification-categories/ROOM"));
        perform204(delete("/api/me/notification-categories/ROOM"));

        assertThat(sent).containsExactly(
                EnableNotificationCategoryCommand.of(PLAYER, NotificationCategory.ROOM),
                DisableNotificationCategoryCommand.of(PLAYER, NotificationCategory.ROOM));
    }

    @Test
    void an_installation_is_registered_by_put_and_unregistered_by_delete() throws Exception {
        perform204(put("/api/me/push-devices/" + INSTALLATION).contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"ExponentPushToken[abc]\",\"platform\":\"ANDROID\"}"));
        perform204(delete("/api/me/push-devices/" + INSTALLATION));

        assertThat(sent).containsExactly(
                RegisterPushDeviceCommand.of(PLAYER, new InstallationIdentifier(INSTALLATION),
                        new PushToken("ExponentPushToken[abc]"), PushPlatform.ANDROID),
                UnregisterPushDeviceCommand.of(PLAYER, new InstallationIdentifier(INSTALLATION)));
    }

    @Test
    void a_malformed_installation_or_a_device_without_token_is_refused_before_notification() throws Exception {
        mockMvc.perform(delete("/api/me/push-devices/short")).andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/me/push-devices/" + INSTALLATION).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\" \",\"platform\":\"ANDROID\"}"))
                .andExpect(status().isBadRequest());

        assertThat(sent).isEmpty();
    }

    private void perform204(MockHttpServletRequestBuilder request) throws Exception {
        MvcResult result = mockMvc.perform(request).andExpect(request().asyncStarted()).andReturn();
        mockMvc.perform(asyncDispatch(result)).andExpect(status().isNoContent());
    }
}
