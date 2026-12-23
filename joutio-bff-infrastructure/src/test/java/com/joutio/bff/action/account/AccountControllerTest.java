package com.joutio.bff.action.account;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.account.application.port.in.DeleteAccountUseCase;
import com.joutio.bff.account.domain.command.ConfirmAccountDeletionCommand;
import com.joutio.bff.account.domain.model.AccountDeletionCode;
import com.joutio.bff.shared.infrastructure.in.api.TestSecurity;
import com.joutio.identity.domain.command.UserCommand.UpdateBirthDateCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Le compte : la date de naissance part à identity, la suppression passe par la vérification du code. */
class AccountControllerTest {

    private static final UserIdentifier USER = new UserIdentifier("user-1");

    private final CommandGateway commands = mock(CommandGateway.class);
    private final DeleteAccountUseCase deleteAccount = mock(DeleteAccountUseCase.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        when(commands.send(any())).thenReturn(CompletableFuture.completedFuture(null));
        when(deleteAccount.delete(any())).thenReturn(CompletableFuture.completedFuture(null));
        mockMvc = MockMvcBuilders.standaloneSetup(new AccountController(commands, deleteAccount))
                .setCustomArgumentResolvers(TestSessions.resolver())
                .build();
        TestSecurity.authenticate("user-1");
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void the_birth_date_is_given_by_the_player_themself() throws Exception {
        perform204(put("/api/me/account/birth-date").contentType(MediaType.APPLICATION_JSON)
                .content("{\"birthDate\":\"2000-05-17\"}"));

        verify(commands).send(new UpdateBirthDateCommand(USER, LocalDate.of(2000, 5, 17), USER));
    }

    @Test
    void the_deletion_is_confirmed_with_the_code_received_by_email() throws Exception {
        perform204(post("/api/me/deletion").contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"123456\"}"));

        verify(deleteAccount).delete(new ConfirmAccountDeletionCommand(USER, new AccountDeletionCode("123456")));
    }

    private void perform204(MockHttpServletRequestBuilder request) throws Exception {
        MvcResult result = mockMvc.perform(request).andExpect(request().asyncStarted()).andReturn();
        mockMvc.perform(asyncDispatch(result)).andExpect(status().isNoContent());
    }
}
