package com.joutio.bff.telemetry.application.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.joutio.bff.telemetry.domain.command.RecordClientErrorCommand;
import com.joutio.bff.telemetry.domain.command.RecordProductEventCommand;
import com.joutio.bff.telemetry.domain.model.ProductEventTags;
import com.joutio.bff.telemetry.domain.model.TelemetryOutcome;
import com.joutio.bff.telemetry.domain.model.TelemetryRules;
import com.joutio.bff.telemetry.application.port.in.RecordClientErrorUseCase;
import com.joutio.bff.telemetry.application.port.in.RecordProductEventUseCase;
import com.joutio.bff.telemetry.application.port.out.TelemetryRecorderPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.annotation.Service;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Télémétrie produit et erreurs navigateur, 100 % interne : allowlist d'événements, étiquettes bornées et limite de
 * débit mémoire par joueur et par type, puis enregistrement par {@link TelemetryRecorderPort}.
 */
@Service
public class TelemetryService implements RecordProductEventUseCase, RecordClientErrorUseCase {

    private final TelemetryRecorderPort recorder;
    private final Cache<String, AtomicInteger> windows = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(1))
            .maximumSize(10_000)
            .build();

    public TelemetryService(TelemetryRecorderPort recorder) {
        this.recorder = recorder;
    }

    @Override
    public TelemetryOutcome recordProductEvent(RecordProductEventCommand command) {
        if (!command.name().known()) {
            return TelemetryOutcome.INVALID;
        }
        if (!allow("event:", command.player(), TelemetryRules.EVENTS_PER_MINUTE)) {
            return TelemetryOutcome.RATE_LIMITED;
        }
        recorder.productEvent(ProductEventTags.of(command.name(), command.properties()));
        return TelemetryOutcome.ACCEPTED;
    }

    @Override
    public TelemetryOutcome recordClientError(RecordClientErrorCommand command) {
        if (!allow("error:", command.player(), TelemetryRules.ERRORS_PER_MINUTE)) {
            return TelemetryOutcome.RATE_LIMITED;
        }
        recorder.clientError(command.report().sanitized());
        return TelemetryOutcome.ACCEPTED;
    }

    private boolean allow(String kind, UserIdentifier player, int limit) {
        AtomicInteger counter = windows.get(kind + player.value(), _ -> new AtomicInteger());
        return counter.incrementAndGet() <= limit;
    }
}
