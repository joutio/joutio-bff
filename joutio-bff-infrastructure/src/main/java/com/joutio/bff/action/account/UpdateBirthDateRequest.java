package com.joutio.bff.action.account;

import com.joutio.identity.domain.command.UserCommand.UpdateBirthDateCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/** Corps de {@code PUT /api/me/account/birth-date} : la date de naissance privée ; identity exige 15 ans. */
public record UpdateBirthDateRequest(@NotNull LocalDate birthDate) {

    public UpdateBirthDateCommand toCommand(UserIdentifier userId) {
        return new UpdateBirthDateCommand(userId, birthDate, userId);
    }
}
