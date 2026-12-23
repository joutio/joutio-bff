package com.joutio.bff.telemetry.application.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.joutio.bff.telemetry.application.port.in.RecordClientErrorUseCase;
import com.joutio.bff.telemetry.application.port.out.TelemetryRecorderPort;
import com.joutio.bff.telemetry.domain.command.RecordClientErrorCommand;
import com.joutio.bff.telemetry.domain.model.TelemetryOutcome;
import com.joutio.bff.telemetry.domain.model.TelemetryRules;
import com.joutio.identity.domain.identifier.UserIdentifier;
import org.jmolecules.ddd.annotation.Service;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Erreurs navigateur, 100 % interne : limite de débit mémoire par joueur, puis enregistrement par
 * {@link TelemetryRecorderPort}.
 */
@Service
public class TelemetryService implements RecordClientErrorUseCase {

    private final TelemetryRecorderPort recorder;
    private final Cache<String, AtomicInteger> windows = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(1))
            .maximumSize(10_000)
            .build();

    public TelemetryService(TelemetryRecorderPort recorder) {
        this.recorder = recorder;
    }

    @Override
    public TelemetryOutcome recordClientError(RecordClientErrorCommand command) {
        if (!allow(command.player(), TelemetryRules.ERRORS_PER_MINUTE)) {
            return TelemetryOutcome.RATE_LIMITED;
        }
        recorder.clientError(command.report().sanitized());
        return TelemetryOutcome.ACCEPTED;
    }

    private boolean allow(UserIdentifier player, int limit) {
        AtomicInteger counter = windows.get(player.value(), _ -> new AtomicInteger());
        return counter.incrementAndGet() <= limit;
    }
}
