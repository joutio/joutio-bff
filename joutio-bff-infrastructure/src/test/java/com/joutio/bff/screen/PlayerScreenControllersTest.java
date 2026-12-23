package com.joutio.bff.screen;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.screen.history.HistoryScreen;
import com.joutio.bff.screen.history.HistoryScreenController;
import com.joutio.bff.screen.history.HistoryScreenRequest;
import com.joutio.bff.screen.history.HistoryService;
import com.joutio.bff.screen.history.HistorySort;
import com.joutio.bff.screen.player.PlayerScreenController;
import com.joutio.bff.screen.player.PlayerService;
import com.joutio.bff.screen.search.SearchScreenController;
import com.joutio.bff.screen.search.SearchService;
import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.bff.screen.streak.StreakScreenController;
import com.joutio.bff.screen.streak.StreakService;
import com.joutio.bff.shared.infrastructure.in.api.TestSecurity;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.microservice.core.infrastructure.in.api.request.PageRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Les routes des écrans du joueur : paramètres liés et bornés, joueur de la session. */
class PlayerScreenControllersTest {

    private final HistoryService history = mock(HistoryService.class);
    private final PlayerService player = mock(PlayerService.class);
    private final SearchService search = mock(SearchService.class);
    private final StreakService streak = mock(StreakService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new HistoryScreenController(history),
                        new PlayerScreenController(player),
                        new SearchScreenController(search),
                        new StreakScreenController(streak))
                .setCustomArgumentResolvers(TestSessions.resolver())
                .setValidator(validator)
                .build();
        TestSecurity.authenticate("me");
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void the_history_binds_its_filters() throws Exception {
        HistoryScreenRequest request = new HistoryScreenRequest("ada", null, PlayerType.HUMAN, null,
                HistorySort.OLDEST, 0, 10);
        when(history.screen(ME, request)).thenReturn(completedFuture(
                new HistoryScreen(ScreenPages.empty(new PageRequest(0, 10)), null, null)));

        MvcResult result = mockMvc.perform(get("/api/screens/history").param("opponentId", "ada")
                .param("opponentType", "HUMAN").param("sort", "OLDEST").param("page", "0").param("size", "10"))
                .andReturn();

        mockMvc.perform(asyncDispatch(result)).andExpect(status().isOk());
        verify(history).screen(ME, request);
    }

    @Test
    void the_sheet_of_a_player_is_read_for_the_reader() throws Exception {
        when(player.screen(ME, "ada")).thenReturn(completedFuture(null));

        MvcResult result = mockMvc.perform(get("/api/screens/players/ada")).andReturn();

        mockMvc.perform(asyncDispatch(result)).andExpect(status().isOk());
        verify(player).screen(ME, "ada");
    }

    @Test
    void a_search_of_less_than_two_characters_is_refused() throws Exception {
        mockMvc.perform(get("/api/screens/search").param("q", "a")).andExpect(status().isBadRequest());

        verifyNoInteractions(search);
    }

    @Test
    void the_streak_binds_its_window() throws Exception {
        when(streak.screen(any(), any())).thenReturn(completedFuture(null));

        MvcResult result = mockMvc.perform(get("/api/screens/profile/streak")
                .param("from", "2026-01-01").param("to", "2026-06-30")).andReturn();

        mockMvc.perform(asyncDispatch(result)).andExpect(status().isOk());
    }
}
