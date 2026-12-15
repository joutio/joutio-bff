package com.joutio.bff.infrastructure.in.api;

import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import com.joutio.bff.application.service.account.AccountDeletionService;
import com.joutio.microservice.security.SecurityHelper;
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

    private final AccountDeletionService accountDeletionService;

    public MeController(AccountDeletionService accountDeletionService) {
        this.accountDeletionService = accountDeletionService;
    }

    /** Envoie le code OTP de confirmation de suppression à l'email du compte ({@code delete-account}). */
    @PostMapping("/deletion-code")
    public CompletableFuture<ResponseEntity<Void>> requestDeletionCode() {
        return accountDeletionService.requestCode(SecurityHelper.getUserId())
                .thenApply(_ -> ResponseEntity.accepted().build());
    }
}
