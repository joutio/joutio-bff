package com.joutio.bff.shared.infrastructure.in.api;

import com.joutio.bff.shared.infrastructure.in.api.response.ServerTime;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;

/**
 * {@code /api/clock} — horloge serveur (synchronisation des chronos de l'arène).
 */
@RestController
@RequestMapping("/api/clock")
@PrimaryAdapter
public class ClockController {

    private final Clock clock;

    public ClockController(Clock clock) {
        this.clock = clock;
    }

    @GetMapping
    public ResponseEntity<ServerTime> clock() {
        Instant now = clock.instant();
        return ResponseEntity.ok(new ServerTime(now, now.toEpochMilli()));
    }
}
