package com.joutio.bff.account.infrastructure.in.api;

import com.joutio.bff.account.domain.port.in.RequestAccountDeletionCodeUseCase;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.security.SecurityHelper;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** {@code /api/me/deletion-code} — flux d'authentification, hors catalogue. */
@RestController
@RequestMapping("/api/me")
@PrimaryAdapter
public class MeController {

    private final RequestAccountDeletionCodeUseCase requestAccountDeletionCode;

    public MeController(RequestAccountDeletionCodeUseCase requestAccountDeletionCode) {
        this.requestAccountDeletionCode = requestAccountDeletionCode;
    }

    /** Envoie le code OTP de confirmation de suppression à l'email du compte ({@code delete-account}). */
    @PostMapping("/deletion-code")
    public CompletableFuture<ResponseEntity<Void>> requestDeletionCode() {
        UserIdentifier userId = new UserIdentifier(SecurityHelper.getUserId());
        return requestAccountDeletionCode.requestDeletionCode(userId)
                .thenApply(_ -> ResponseEntity.accepted().build());
    }
}
