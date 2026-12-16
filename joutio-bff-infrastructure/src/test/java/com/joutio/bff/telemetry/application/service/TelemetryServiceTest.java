package com.joutio.bff.telemetry.application.service;

import com.joutio.bff.telemetry.domain.command.RecordClientErrorCommand;
import com.joutio.bff.telemetry.domain.command.RecordProductEventCommand;
import com.joutio.bff.telemetry.domain.model.ClientErrorReport;
import com.joutio.bff.telemetry.domain.model.ProductEventName;
import com.joutio.bff.telemetry.domain.model.ProductEventProperties;
import com.joutio.bff.telemetry.domain.model.ProductEventTags;
import com.joutio.bff.telemetry.domain.model.TelemetryOutcome;
import com.joutio.bff.telemetry.application.port.out.TelemetryRecorderPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class TelemetryServiceTest {

    private final RecordingRecorder recorder = new RecordingRecorder();
    private final TelemetryService service = new TelemetryService(recorder);

    @Test
    void records_allowed_product_event_with_bounded_tags() {
        TelemetryOutcome outcome = service.recordProductEvent(event("user-1", "duel_start_requested",
                Map.of("mode", "PUBLIC", "first", "true", "outcome", "jackpot")));

        assertThat(outcome).isEqualTo(TelemetryOutcome.ACCEPTED);
        assertThat(recorder.events).containsExactly(new ProductEventTags(
                new ProductEventName("duel_start_requested"),
                "public",
                "true",
                "unknown",
                "",
                ""));
    }

    @Test
    void records_onboarding_events() {
        assertThat(service.recordProductEvent(event("user-1", "onboarding_started", Map.of())))
                .isEqualTo(TelemetryOutcome.ACCEPTED);
        assertThat(service.recordProductEvent(event("user-1", "onboarding_completed", Map.of("topics", "3"))))
                .isEqualTo(TelemetryOutcome.ACCEPTED);
        assertThat(service.recordProductEvent(event("user-1", "onboarding_skipped", Map.of())))
                .isEqualTo(TelemetryOutcome.ACCEPTED);
    }

    @Test
    void rejects_unknown_event_without_recording_it() {
        TelemetryOutcome outcome = service.recordProductEvent(event("user-1", "event_libre", Map.of()));

        assertThat(outcome).isEqualTo(TelemetryOutcome.INVALID);
        assertThat(recorder.events).isEmpty();
    }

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
    void rate_limits_events_per_player() {
        for (int i = 0; i < 120; i++) {
            assertThat(service.recordProductEvent(event("user-1", "play_mode_opened", Map.of())))
                    .isEqualTo(TelemetryOutcome.ACCEPTED);
        }

        assertThat(service.recordProductEvent(event("user-1", "play_mode_opened", Map.of())))
                .isEqualTo(TelemetryOutcome.RATE_LIMITED);
        assertThat(service.recordProductEvent(event("user-2", "play_mode_opened", Map.of())))
                .isEqualTo(TelemetryOutcome.ACCEPTED);
    }

    private static RecordProductEventCommand event(String player, String name, Map<String, String> properties) {
        return new RecordProductEventCommand(
                new UserIdentifier(player),
                new ProductEventName(name),
                new ProductEventProperties(properties));
    }

    private static final class RecordingRecorder implements TelemetryRecorderPort {

        private final List<ProductEventTags> events = new ArrayList<>();
        private final List<ClientErrorReport> errors = new ArrayList<>();

        @Override
        public void productEvent(ProductEventTags tags) {
            events.add(tags);
        }

        @Override
        public void clientError(ClientErrorReport report) {
            errors.add(report);
        }
    }
}
