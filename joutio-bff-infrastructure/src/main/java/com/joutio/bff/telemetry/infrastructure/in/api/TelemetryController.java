package com.joutio.bff.telemetry.infrastructure.in.api;

import com.joutio.bff.telemetry.domain.model.TelemetryOutcome;
import com.joutio.bff.telemetry.domain.port.in.RecordClientErrorUseCase;
import com.joutio.bff.telemetry.domain.port.in.RecordProductEventUseCase;
import com.joutio.bff.telemetry.infrastructure.in.api.request.RecordClientErrorRequest;
import com.joutio.bff.telemetry.infrastructure.in.api.request.RecordProductEventRequest;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.security.SecurityHelper;
import jakarta.validation.Valid;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /api/telemetry} — collecte best-effort de l'activation produit et des erreurs navigateur.
 * Aucun SaaS : les données partent en métriques Prometheus et logs Alloy/Loki/Grafana.
 */
@RestController
@RequestMapping("/api/telemetry")
@PrimaryAdapter
public class TelemetryController {

    private final RecordProductEventUseCase recordProductEvent;
    private final RecordClientErrorUseCase recordClientError;

    public TelemetryController(RecordProductEventUseCase recordProductEvent,
                               RecordClientErrorUseCase recordClientError) {
        this.recordProductEvent = recordProductEvent;
        this.recordClientError = recordClientError;
    }

    @PostMapping("/events")
    public ResponseEntity<Void> event(@Valid @RequestBody RecordProductEventRequest request) {
        TelemetryOutcome outcome = recordProductEvent.recordProductEvent(request.toCommand(player()));
        return respond(outcome);
    }

    @PostMapping("/client-errors")
    public ResponseEntity<Void> clientError(@Valid @RequestBody RecordClientErrorRequest request) {
        TelemetryOutcome outcome = recordClientError.recordClientError(request.toCommand(player()));
        return respond(outcome);
    }

    private static UserIdentifier player() {
        return new UserIdentifier(SecurityHelper.getUserId());
    }

    private static ResponseEntity<Void> respond(TelemetryOutcome outcome) {
        return switch (outcome) {
            case ACCEPTED -> ResponseEntity.accepted().build();
            case INVALID -> ResponseEntity.badRequest().build();
            case RATE_LIMITED -> ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
        };
    }
}
