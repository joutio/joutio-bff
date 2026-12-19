package com.joutio.bff.catalog.infrastructure.in.declaration.account.request;

import com.joutio.bff.account.domain.command.ConfirmAccountDeletionCommand;
import com.joutio.bff.account.domain.model.AccountDeletionCode;
import com.joutio.bff.account.domain.model.SessionPlayer;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code delete-account} : le code OTP reçu par e-mail. */
public record ConfirmAccountDeletionRequest(@NotBlank String code) {

    public ConfirmAccountDeletionCommand toCommand(SessionPlayer player, Instant at) {
        return new ConfirmAccountDeletionCommand(
                player.userId(),
                new AccountDeletionCode(code),
                at);
    }
}
