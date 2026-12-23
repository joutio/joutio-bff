package com.joutio.bff.action.workshop;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.account.application.port.in.ReadCurrentSessionPlayerUseCase;
import com.joutio.bff.account.infrastructure.config.AccountWebConfiguration;
import com.joutio.bff.shared.infrastructure.in.api.TestSecurity;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.microservice.MicroserviceProperties;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.exception.GlobalExceptionHandler;
import com.joutio.theme.domain.command.QuestionCommand.UpdateQuestionContentCommand;
import com.joutio.theme.domain.command.TopicCommand.UpdateTopicNameCommand;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Clock;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Les routes de l'atelier par langue ({@code /{language}}) dans la tranche web réelle : la langue se lit par son code,
 * comme dans le JSON ({@code WebConversionAutoConfiguration} du SDK), et un code inconnu est un refus du client.
 */
@WebMvcTest(useDefaultFilters = false, includeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
        classes = {TopicWorkshopController.class, QuestionWorkshopController.class, AccountWebConfiguration.class}))
@AutoConfigureMockMvc(addFilters = false)
@Import(WorkshopLanguageRoutesTest.Web.class)
class WorkshopLanguageRoutesTest {

    /** Le joueur connecté par la configuration réelle du BFF, et le gestionnaire d'erreurs du SDK. */
    @TestConfiguration
    @EnableConfigurationProperties(MicroserviceProperties.class)
    @Import(GlobalExceptionHandler.class)
    static class Web {

        @Bean
        ReadCurrentSessionPlayerUseCase sessionPlayers() {
            return TestSessions.players();
        }

        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CommandGateway commands;

    @MockitoBean
    private TopicReads topics;

    @BeforeEach
    void setUp() {
        TestSecurity.authenticate("user-1");
        when(commands.send(any())).thenReturn(CompletableFuture.completedFuture(null));
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void a_topic_name_is_sent_in_the_language_of_the_path() throws Exception {
        MvcResult result = mockMvc.perform(put("/api/topics/t1/names/en")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Orbits\"}"))
                .andReturn();

        mockMvc.perform(asyncDispatch(result)).andExpect(status().isNoContent());
        verify(commands).send(argThat(command -> command instanceof UpdateTopicNameCommand name
                && name.language() == Language.EN));
    }

    @Test
    void a_question_content_is_sent_in_the_language_of_the_path() throws Exception {
        MvcResult result = mockMvc.perform(put("/api/questions/q1/contents/fr")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text":"Quelle planète ?","answers":{"A":"Mars","B":"Vénus","C":"Terre","D":"Jupiter"},
                                 "imageAlt":null}"""))
                .andReturn();

        mockMvc.perform(asyncDispatch(result)).andExpect(status().isNoContent());
        verify(commands).send(argThat(command -> command instanceof UpdateQuestionContentCommand content
                && content.content().language() == Language.FR));
    }

    @Test
    void an_unknown_language_is_refused_before_any_command() throws Exception {
        mockMvc.perform(put("/api/topics/t1/names/xx")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Orbits\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:joutio:language:unsupported"));
        verify(commands, never()).send(any());
    }
}
