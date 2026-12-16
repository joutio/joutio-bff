package com.joutio.bff.telemetry.infrastructure.in.api;

import com.joutio.bff.session.TestSessions;
import com.joutio.bff.shared.infrastructure.in.api.TestSecurity;
import com.joutio.bff.telemetry.domain.command.RecordClientErrorCommand;
import com.joutio.bff.telemetry.domain.command.RecordProductEventCommand;
import com.joutio.bff.telemetry.domain.model.ClientErrorReport;
import com.joutio.bff.telemetry.domain.model.ProductEventName;
import com.joutio.bff.telemetry.domain.model.ProductEventProperties;
import com.joutio.bff.telemetry.domain.model.TelemetryOutcome;
import com.joutio.bff.telemetry.application.port.in.RecordClientErrorUseCase;
import com.joutio.bff.telemetry.application.port.in.RecordProductEventUseCase;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TelemetryControllerTest {

    private static final String USER_ID = "user-1";
    private static final UserIdentifier PLAYER = new UserIdentifier(USER_ID);

    private final RecordProductEventUseCase recordProductEvent = mock(RecordProductEventUseCase.class);
    private final RecordClientErrorUseCase recordClientError = mock(RecordClientErrorUseCase.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        TelemetryController controller = new TelemetryController(recordProductEvent, recordClientError);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(TestSessions.resolver()).build();
        TestSecurity.authenticate(USER_ID);
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void accepts_product_event_without_echoing_the_user() throws Exception {
        RecordProductEventCommand command = event("duel_start_requested", Map.of("mode", "public", "first", "true"));
        when(recordProductEvent.recordProductEvent(command)).thenReturn(TelemetryOutcome.ACCEPTED);

        mockMvc.perform(post("/api/telemetry/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"duel_start_requested","properties":{"mode":"public","first":"true"}}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(content().string(""));

        verify(recordProductEvent).recordProductEvent(command);
    }

    @Test
    void rejects_unknown_product_event() throws Exception {
        when(recordProductEvent.recordProductEvent(event("unknown", Map.of()))).thenReturn(TelemetryOutcome.INVALID);

        mockMvc.perform(post("/api/telemetry/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"unknown"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returns_429_when_rate_limited() throws Exception {
        when(recordProductEvent.recordProductEvent(event("play_mode_opened", Map.of())))
                .thenReturn(TelemetryOutcome.RATE_LIMITED);

        mockMvc.perform(post("/api/telemetry/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"play_mode_opened"}
                                """))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void accepts_client_error_without_echoing_the_user() throws Exception {
        ClientErrorReport report = new ClientErrorReport(
                "JS_ERROR", "boom", "stack", "/topics/{id}", "build-1", "window.error");
        RecordClientErrorCommand command = new RecordClientErrorCommand(PLAYER, report);
        when(recordClientError.recordClientError(command)).thenReturn(TelemetryOutcome.ACCEPTED);

        mockMvc.perform(post("/api/telemetry/client-errors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"JS_ERROR","message":"boom","stack":"stack","route":"/topics/{id}","buildId":"build-1","source":"window.error"}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(content().string(""));

        verify(recordClientError).recordClientError(command);
    }

    @Test
    void rejects_blank_client_error_message() throws Exception {
        mockMvc.perform(post("/api/telemetry/client-errors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"JS_ERROR","message":""}
                                """))
                .andExpect(status().isBadRequest());
    }

    private static RecordProductEventCommand event(String name, Map<String, String> properties) {
        return new RecordProductEventCommand(
                PLAYER,
                new ProductEventName(name),
                new ProductEventProperties(properties));
    }
}
