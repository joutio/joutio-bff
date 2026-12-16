package com.joutio.bff.telemetry.infrastructure.out.metrics;

import com.joutio.bff.telemetry.domain.model.ClientErrorReport;
import com.joutio.bff.telemetry.domain.model.ProductEventTags;
import com.joutio.bff.telemetry.application.port.out.TelemetryRecorderPort;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Compteurs Prometheus ({@code joutio.product.events}, {@code joutio.client.errors}) et logs structurés
 * {@code client_error} (Alloy vers Loki).
 */
@Component
@SecondaryAdapter
public class MicrometerTelemetryAdapter implements TelemetryRecorderPort {

    private static final Logger logger = LoggerFactory.getLogger(MicrometerTelemetryAdapter.class);

    private final MeterRegistry meterRegistry;

    public MicrometerTelemetryAdapter(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    @Override
    public void productEvent(ProductEventTags tags) {
        Counter.builder("joutio.product.events")
                .description("Événements produit émis par le client web")
                .tags(
                        "event", tags.event().value(),
                        "mode", tags.mode(),
                        "first", tags.first(),
                        "outcome", tags.outcome(),
                        "bot", tags.bot(),
                        "auto", tags.auto())
                .register(meterRegistry)
                .increment();
    }

    @Override
    public void clientError(ClientErrorReport report) {
        Counter.builder("joutio.client.errors")
                .description("Erreurs remontées par le client web")
                .tags("type", report.type(), "route", report.route())
                .register(meterRegistry)
                .increment();
        logger.warn("client_error type={} route={} build={} source={} message={} stack={}",
                report.type(),
                report.route(),
                report.buildId(),
                report.source(),
                report.message(),
                report.stack());
    }
}
