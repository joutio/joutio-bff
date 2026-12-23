package com.joutio.bff.action.account;

import com.joutio.bff.account.application.port.in.DeleteAccountUseCase;
import com.joutio.bff.account.domain.model.SessionPlayer;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/**
 * Le compte du joueur connecté chez identity. La date de naissance se donne aussi pendant la connexion, comme action
 * requise ; ici, depuis Réglages › Compte.
 */
@RestController
public class AccountController {

    private final CommandGateway commands;
    private final DeleteAccountUseCase deleteAccount;

    public AccountController(CommandGateway commands, DeleteAccountUseCase deleteAccount) {
        this.commands = commands;
        this.deleteAccount = deleteAccount;
    }

    /** La date de naissance privée ; identity refuse un joueur de moins de 15 ans. */
    @PutMapping("/api/me/account/birth-date")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> birthDate(@Valid @RequestBody UpdateBirthDateRequest request,
                                             SessionPlayer player) {
        return commands.send(request.toCommand(player.userId())).thenAccept(_ -> {
                });
    }

    /** Supprime définitivement le compte ; répond une fois la suppression projetée par identity. */
    @PostMapping("/api/me/deletion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> delete(@Valid @RequestBody ConfirmAccountDeletionRequest request,
                                          SessionPlayer player) {
        return deleteAccount.delete(request.toCommand(player.userId()));
    }
}
