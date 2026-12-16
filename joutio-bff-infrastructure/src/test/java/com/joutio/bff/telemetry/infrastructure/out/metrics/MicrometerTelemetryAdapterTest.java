package com.joutio.bff.telemetry.infrastructure.out.metrics;

import com.joutio.bff.telemetry.domain.model.ClientErrorReport;
import com.joutio.bff.telemetry.domain.model.ProductEventName;
import com.joutio.bff.telemetry.domain.model.ProductEventTags;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MicrometerTelemetryAdapterTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final MicrometerTelemetryAdapter adapter = new MicrometerTelemetryAdapter(registry);

    @Test
    void counts_a_product_event_with_its_tags() {
        adapter.productEvent(new ProductEventTags(
                new ProductEventName("duel_start_requested"), "public", "true", "", "", ""));

        assertThat(registry.get("joutio.product.events")
                .tags(
                        "event", "duel_start_requested",
                        "mode", "public",
                        "first", "true",
                        "outcome", "",
                        "bot", "",
                        "auto", "")
                .counter()
                .count()).isEqualTo(1.0);
    }

    @Test
    void counts_a_client_error_by_type_and_route() {
        ClientErrorReport report = new ClientErrorReport(
                "JS_ERROR", "boom", "stack", "/players/123e4567-e89b-12d3-a456-426614174000", "build-1", "window.error");

        adapter.clientError(report.sanitized());

        assertThat(registry.get("joutio.client.errors")
                .tags("type", "JS_ERROR", "route", "/players/{id}")
                .counter()
                .count()).isEqualTo(1.0);
    }
}
