package com.joutio.bff.action.locker;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.shared.infrastructure.in.api.TestSecurity;
import com.joutio.player.domain.command.PlayerLockerCommand.TakeOffAvatarCommand;
import com.joutio.player.domain.command.PlayerLockerCommand.TakeOffTitleCommand;
import com.joutio.player.domain.command.PlayerLockerCommand.WearAvatarCommand;
import com.joutio.player.domain.command.PlayerLockerCommand.WearTitleCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.identifier.TopicIdentifier;
import com.joutio.player.domain.model.AvatarStyle;
import com.joutio.player.domain.model.AvatarTraits;
import com.joutio.player.domain.model.EquippedTitle;
import com.joutio.player.domain.model.PlayerAvatar;
import com.joutio.player.domain.model.TitleTier;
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
import java.util.Map;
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

/** Le casier : porter ou ôter part à player avec la seule intention du joueur, sans instant. */
class LockerControllerTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("user-1");

    private final List<Object> sent = new ArrayList<>();
    private final CommandGateway commands = mock(CommandGateway.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        when(commands.send(any())).thenAnswer(invocation -> {
            sent.add(invocation.getArgument(0));
            return CompletableFuture.completedFuture(null);
        });
        mockMvc = MockMvcBuilders.standaloneSetup(new LockerController(commands))
                .setCustomArgumentResolvers(TestSessions.resolver())
                .build();
        TestSecurity.authenticate("user-1");
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void wearing_and_taking_off_an_avatar_and_a_title_answer_204() throws Exception {
        perform204(put("/api/me/locker/avatar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"style\":\"MICAH\",\"traits\":{\"hair\":\"pixie\"}}"));
        perform204(delete("/api/me/locker/avatar"));
        perform204(put("/api/me/locker/title").contentType(MediaType.APPLICATION_JSON)
                .content("{\"topicId\":\"t1\",\"tier\":\"BRONZE\"}"));
        perform204(delete("/api/me/locker/title"));

        assertThat(sent).containsExactly(
                WearAvatarCommand.of(PLAYER, new PlayerAvatar(AvatarStyle.MICAH, new AvatarTraits(Map.of("hair", "pixie")))),
                TakeOffAvatarCommand.of(PLAYER),
                WearTitleCommand.of(PLAYER, new EquippedTitle(new TopicIdentifier("t1"), new TitleTier("BRONZE"))),
                TakeOffTitleCommand.of(PLAYER));
    }

    @Test
    void a_style_without_traits_is_the_bare_style() throws Exception {
        perform204(put("/api/me/locker/avatar").contentType(MediaType.APPLICATION_JSON).content("{\"style\":\"BASE\"}"));

        assertThat(sent).containsExactly(
                WearAvatarCommand.of(PLAYER, new PlayerAvatar(AvatarStyle.BASE, AvatarTraits.none())));
    }

    private void perform204(MockHttpServletRequestBuilder request) throws Exception {
        MvcResult result = mockMvc.perform(request).andExpect(request().asyncStarted()).andReturn();
        mockMvc.perform(asyncDispatch(result)).andExpect(status().isNoContent());
    }
}
