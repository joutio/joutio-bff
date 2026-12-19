package com.joutio.bff.account.infrastructure.in.api;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.account.application.port.in.RequestAccountDeletionCodeUseCase;
import com.joutio.bff.account.domain.command.RequestAccountDeletionCodeCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.domain.model.security.JoutioPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.concurrent.CompletableFuture;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MeControllerTest {

    private static final String USER_ID = "user-1";

    private final RequestAccountDeletionCodeUseCase requestAccountDeletionCode = mock(RequestAccountDeletionCodeUseCase.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new MeController(requestAccountDeletionCode))
                .setCustomArgumentResolvers(TestSessions.resolver()).build();
        JoutioPrincipal principal = new JoutioPrincipal() {
            @Override
            public String getUserId() {
                return USER_ID;
            }

            @Override
            public String getEmail() {
                return "user@joutio.io";
            }
        };
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(principal, null));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void requestDeletionCode_returnsAccepted() throws Exception {
        when(requestAccountDeletionCode.requestDeletionCode(new RequestAccountDeletionCodeCommand(new UserIdentifier(USER_ID)))).thenReturn(CompletableFuture.completedFuture(null));

        MvcResult result = mockMvc.perform(post("/api/me/deletion-code")).andReturn();
        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isAccepted());

        verify(requestAccountDeletionCode).requestDeletionCode(new RequestAccountDeletionCodeCommand(new UserIdentifier(USER_ID)));
    }
}
