package com.joutio.bff.action.topic;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.shared.infrastructure.in.api.TestSecurity;
import com.joutio.player.domain.command.PlayerTopicFollowCommand.FollowTopicCommand;
import com.joutio.player.domain.command.PlayerTopicFollowCommand.UnfollowTopicCommand;
import com.joutio.player.domain.identifier.TopicIdentifier;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

/** Suivre un sujet : le suivi part à player entre le joueur connecté et le sujet du chemin. */
class TopicFollowControllerTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("user-1");
    private static final TopicIdentifier TOPIC = new TopicIdentifier("t1");

    private final List<Object> sent = new ArrayList<>();
    private final CommandGateway commands = mock(CommandGateway.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        when(commands.send(any())).thenAnswer(invocation -> {
            sent.add(invocation.getArgument(0));
            return CompletableFuture.completedFuture(null);
        });
        mockMvc = MockMvcBuilders.standaloneSetup(new TopicFollowController(commands))
                .setCustomArgumentResolvers(TestSessions.resolver())
                .build();
        TestSecurity.authenticate("user-1");
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void following_a_topic_answers_204() throws Exception {
        perform204(put("/api/me/followed-topics/t1"));
        perform204(delete("/api/me/followed-topics/t1"));

        assertThat(sent).containsExactly(
                FollowTopicCommand.of(PLAYER, TOPIC),
                UnfollowTopicCommand.of(PLAYER, TOPIC));
    }

    private void perform204(MockHttpServletRequestBuilder request) throws Exception {
        MvcResult result = mockMvc.perform(request).andExpect(request().asyncStarted()).andReturn();
        mockMvc.perform(asyncDispatch(result)).andExpect(status().isNoContent());
    }
}
