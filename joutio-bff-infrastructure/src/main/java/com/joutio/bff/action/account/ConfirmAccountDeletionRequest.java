package com.joutio.bff.action.account;

import com.joutio.bff.account.domain.command.ConfirmAccountDeletionCommand;
import com.joutio.bff.account.domain.model.AccountDeletionCode;
import com.joutio.identity.domain.identifier.UserIdentifier;
import jakarta.validation.constraints.NotBlank;

/** Corps de {@code POST /api/me/deletion} : le code reçu par e-mail ({@code POST /api/me/deletion-code}). */
public record ConfirmAccountDeletionRequest(@NotBlank String code) {

    public ConfirmAccountDeletionCommand toCommand(UserIdentifier userId) {
        return new ConfirmAccountDeletionCommand(userId, new AccountDeletionCode(code));
    }
}
