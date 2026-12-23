package com.joutio.bff.action.profile;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.shared.infrastructure.in.api.TestSecurity;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerBioCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerCountryCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerPseudonymCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.CountryCode;
import com.joutio.player.domain.model.PlayerBio;
import com.joutio.player.domain.model.Pseudonym;
import com.joutio.player.domain.query.PseudonymAvailability;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Les champs du profil : chacun part à player au nom du joueur connecté ; effacer envoie une valeur nulle. */
class ProfileControllerTest {

    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("user-1");

    private final List<Object> sent = new ArrayList<>();
    private final CommandGateway commands = mock(CommandGateway.class);
    private final PlayerReads players = mock(PlayerReads.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        when(commands.send(any())).thenAnswer(invocation -> {
            sent.add(invocation.getArgument(0));
            return CompletableFuture.completedFuture(null);
        });
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new ProfileController(commands, players))
                .setCustomArgumentResolvers(TestSessions.resolver())
                .build();
        TestSecurity.authenticate("user-1");
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void a_new_pseudonym_bio_or_country_answers_204() throws Exception {
        perform204(put("/api/me/profile/pseudonym").contentType(MediaType.APPLICATION_JSON)
                .content("{\"pseudonym\":\"Mel_42\"}"));
        perform204(put("/api/me/profile/bio").contentType(MediaType.APPLICATION_JSON)
                .content("{\"bio\":\"Passionnée d'histoire\"}"));
        perform204(put("/api/me/profile/country").contentType(MediaType.APPLICATION_JSON)
                .content("{\"country\":\"FR\"}"));

        assertThat(sent).containsExactly(
                UpdatePlayerPseudonymCommand.of(PLAYER, PLAYER, new Pseudonym("Mel_42")),
                UpdatePlayerBioCommand.of(PLAYER, PLAYER, new PlayerBio("Passionnée d'histoire")),
                UpdatePlayerCountryCommand.of(PLAYER, PLAYER, new CountryCode("FR")));
    }

    @Test
    void deleting_a_field_clears_it() throws Exception {
        perform204(delete("/api/me/profile/bio"));

        assertThat(sent).containsExactly(UpdatePlayerBioCommand.of(PLAYER, PLAYER, null));
    }

    @Test
    void a_blank_bio_is_refused_before_player() throws Exception {
        mockMvc.perform(put("/api/me/profile/bio").contentType(MediaType.APPLICATION_JSON).content("{\"bio\":\" \"}"))
                .andExpect(status().isBadRequest());

        assertThat(sent).isEmpty();
    }

    @Test
    void the_availability_of_a_pseudonym_is_relayed() throws Exception {
        when(players.pseudonymAvailability(any(), any()))
                .thenReturn(CompletableFuture.completedFuture(new PseudonymAvailability("Ada", true, false)));

        MvcResult result = mockMvc.perform(get("/api/pseudonyms/Ada/availability")).andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.available").value(false));
    }

    private void perform204(MockHttpServletRequestBuilder request) throws Exception {
        MvcResult result = mockMvc.perform(request).andExpect(request().asyncStarted()).andReturn();
        mockMvc.perform(asyncDispatch(result)).andExpect(status().isNoContent());
    }
}
