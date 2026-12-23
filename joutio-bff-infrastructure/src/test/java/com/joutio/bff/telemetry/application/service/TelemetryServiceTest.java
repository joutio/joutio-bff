package com.joutio.bff.telemetry.application.service;

import com.joutio.bff.telemetry.application.port.out.TelemetryRecorderPort;
import com.joutio.bff.telemetry.domain.command.RecordClientErrorCommand;
import com.joutio.bff.telemetry.domain.model.ClientErrorReport;
import com.joutio.bff.telemetry.domain.model.TelemetryOutcome;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TelemetryServiceTest {

    private final RecordingRecorder recorder = new RecordingRecorder();
    private final TelemetryService service = new TelemetryService(recorder);

    @Test
    void records_a_sanitized_client_error() {
        ClientErrorReport report = new ClientErrorReport(
                "WEIRD",
                "boom\nagain",
                "stack",
                "/players/123e4567-e89b-12d3-a456-426614174000/games/42",
                "build-1",
                null);

        TelemetryOutcome outcome = service.recordClientError(
                new RecordClientErrorCommand(new UserIdentifier("user-1"), report));

        assertThat(outcome).isEqualTo(TelemetryOutcome.ACCEPTED);
        assertThat(recorder.errors).containsExactly(new ClientErrorReport(
                "UNKNOWN",
                "boom again",
                "stack",
                "/players/{id}/games/{id}",
                "build-1",
                ""));
    }

    @Test
    void rate_limits_client_errors_per_player() {
        for (int i = 0; i < 20; i++) {
            assertThat(service.recordClientError(error("user-1"))).isEqualTo(TelemetryOutcome.ACCEPTED);
        }

        assertThat(service.recordClientError(error("user-1"))).isEqualTo(TelemetryOutcome.RATE_LIMITED);
        assertThat(service.recordClientError(error("user-2"))).isEqualTo(TelemetryOutcome.ACCEPTED);
    }

    private static RecordClientErrorCommand error(String player) {
        return new RecordClientErrorCommand(new UserIdentifier(player),
                new ClientErrorReport("JS_ERROR", "boom", null, "/", null, null));
    }

    private static final class RecordingRecorder implements TelemetryRecorderPort {

        private final List<ClientErrorReport> errors = new ArrayList<>();

        @Override
        public void clientError(ClientErrorReport report) {
            errors.add(report);
        }
    }
}
