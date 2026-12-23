package com.joutio.bff.account.infrastructure.in.api;

import com.joutio.bff.account.application.port.in.RequestAccountDeletionCodeUseCase;
import com.joutio.bff.account.domain.command.RequestAccountDeletionCodeCommand;
import com.joutio.bff.account.domain.model.SessionPlayer;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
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
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CompletableFuture<Void> requestDeletionCode(SessionPlayer player) {
        return requestAccountDeletionCode.requestDeletionCode(new RequestAccountDeletionCodeCommand(player.userId()));
    }
}
