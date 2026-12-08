package com.joutio.bff.infrastructure.in.api;

import com.joutio.bff.application.AccountDeletionService;
import com.joutio.bff.application.PlayerReads;
import com.joutio.identity.domain.model.AccountPolicy;
import com.joutio.microservice.security.SecurityHelper;
import com.joutio.player.domain.model.PlayerBlock;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/me} — ce qui reste hors catalogue pour le joueur connecté : ses blocages (ids, plus récents d'abord ; le
 * client compose chaque ligne), les règles du compte en vigueur (le client juge le compte avec elles) et la demande du
 * code OTP de suppression (flux d'authentification). Les commandes du
 * compte sont au catalogue.
 */
@RestController
@RequestMapping("/api/me")
public class MeController {

    private final PlayerReads reads;
    private final AccountDeletionService accountDeletionService;

    public MeController(PlayerReads reads, AccountDeletionService accountDeletionService) {
        this.reads = reads;
        this.accountDeletionService = accountDeletionService;
    }

    @GetMapping("/blocked")
    public CompletableFuture<List<PlayerBlock>> blocked() {
        return reads.blocked(SecurityHelper.getUserId());
    }

    /** CGU en vigueur et date depuis laquelle la date de naissance est exigée (identity), communes à tous. */
    @GetMapping("/account-policy")
    public CompletableFuture<AccountPolicy> accountPolicy() {
        return reads.accountPolicy();
    }

    /** Envoie le code OTP de confirmation de suppression à l'email du compte ({@code delete-account}). */
    @PostMapping("/deletion-code")
    public CompletableFuture<ResponseEntity<Void>> requestDeletionCode() {
        return accountDeletionService.requestCode(SecurityHelper.getUserId())
                .thenApply(_ -> ResponseEntity.accepted().build());
    }
}
