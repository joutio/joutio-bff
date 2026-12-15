package com.joutio.bff.infrastructure.in.api;

import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import com.joutio.bff.infrastructure.in.api.response.ServerTime;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/**
 * {@code /api/clock} — horloge serveur (synchronisation des chronos de l'arène).
 */
@RestController
@RequestMapping("/api/clock")
@PrimaryAdapter
public class ClockController {

    @GetMapping
    public ResponseEntity<ServerTime> clock() {
        Instant now = Instant.now();
        return ResponseEntity.ok(new ServerTime(now, now.toEpochMilli()));
    }
}
