package com.joutio.bff.account.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import org.jmolecules.ddd.types.ValueObject;

/** Code OTP de confirmation de la suppression du compte, envoyé par identity à l'e-mail du compte. */
public record AccountDeletionCode(String value) implements ValueObject {

    public AccountDeletionCode {
        if (value == null || value.isBlank()) {
            throw BffError.INVALID_ACCOUNT_DELETION_CODE.problem();
        }
        value = value.trim();
    }
}
