package com.joutio.bff.catalog.infrastructure.in.declaration.account.request;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.model.TermsVersion;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code accept-terms} : la version des CGU acceptée. */
public record AcceptTermsRequest(@NotBlank String version) {

    public UserCommand.AcceptTermsCommand toCommand(SessionPlayer player) {
        return new UserCommand.AcceptTermsCommand(
                player.userId(),
                new TermsVersion(version),
                Instant.now());
    }
}
