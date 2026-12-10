package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.AccountDeletionService;
import com.joutio.microservice.security.SecurityHelper;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** {@code /api/me/deletion-code} — flux d'authentification, hors catalogue. */
@RestController
@RequestMapping("/api/me")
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
