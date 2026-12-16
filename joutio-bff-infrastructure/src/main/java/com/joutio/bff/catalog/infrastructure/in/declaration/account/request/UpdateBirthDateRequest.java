package com.joutio.bff.catalog.infrastructure.in.declaration.account.request;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.time.LocalDate;

/** Corps de {@code set-birth-date} : la date de naissance privée du joueur connecté. */
public record UpdateBirthDateRequest(@NotNull LocalDate birthDate) {

    /** Le joueur renseigne lui-même sa date. */
    public UserCommand.UpdateBirthDateCommand toCommand(SessionPlayer player) {
        UserIdentifier user = player.userId();
        return new UserCommand.UpdateBirthDateCommand(
                user,
                birthDate,
                user,
                Instant.now());
    }
}
