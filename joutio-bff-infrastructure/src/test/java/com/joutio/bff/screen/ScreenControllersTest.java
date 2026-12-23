package com.joutio.bff.screen;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.screen.challenges.ChallengesScreenController;
import com.joutio.bff.screen.challenges.ChallengesService;
import com.joutio.bff.screen.home.FollowedTopicsScreen;
import com.joutio.bff.screen.home.FollowedTopicsScreenRequest;
import com.joutio.bff.screen.home.FollowedTopicsService;
import com.joutio.bff.screen.home.HomeScreenController;
import com.joutio.bff.screen.home.HomeService;
import com.joutio.microservice.core.infrastructure.in.api.request.PageRequest;
import com.joutio.bff.screen.shell.ShellScreenController;
import com.joutio.bff.screen.shell.ShellScreen;
import com.joutio.bff.screen.shell.ShellService;
import com.joutio.bff.shared.infrastructure.in.api.TestSecurity;
import com.joutio.theme.domain.model.TopicCategory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.List;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Les routes des écrans : le joueur connecté et les paramètres liés, la valeur assemblée en JSON. */
class ScreenControllersTest {

    private final ShellService shell = mock(ShellService.class);
    private final HomeService home = mock(HomeService.class);
    private final FollowedTopicsService followed = mock(FollowedTopicsService.class);
    private final ChallengesService challenges = mock(ChallengesService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new ShellScreenController(shell),
                        new HomeScreenController(home, followed),
                        new ChallengesScreenController(challenges))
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
    void the_shell_is_read_for_the_connected_player() throws Exception {
        when(shell.screen(ME)).thenReturn(completedFuture(new ShellScreen(4, 2, null, List.of())));

        MvcResult result = mockMvc.perform(get("/api/screens/shell")).andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadNotifications").value(4))
                .andExpect(jsonPath("$.challengesBadge").value(2));
    }

    @Test
    void the_followed_tab_binds_universes_and_page() throws Exception {
        FollowedTopicsScreenRequest request = new FollowedTopicsScreenRequest(
                List.of(TopicCategory.HISTORY, TopicCategory.SCIENCE), 1, 10);
        when(followed.screen(ME, request)).thenReturn(completedFuture(FollowedTopicsScreen.empty(new PageRequest(1, 10))));

        MvcResult result = mockMvc.perform(get("/api/screens/home/followed")
                .param("categories", "HISTORY", "SCIENCE").param("page", "1").param("size", "10")).andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topics.pageNumber").value(1));
        verify(followed).screen(ME, request);
    }

    @Test
    void a_page_too_large_is_refused() throws Exception {
        mockMvc.perform(get("/api/screens/challenges").param("size", "500"))
                .andExpect(status().isBadRequest());
    }
}
