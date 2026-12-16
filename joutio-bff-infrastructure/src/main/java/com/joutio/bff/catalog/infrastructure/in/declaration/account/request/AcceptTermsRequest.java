package com.joutio.bff.catalog.infrastructure.in.declaration.account.request;

import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.TermsVersion;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code accept-terms} : la version des CGU acceptée. */
public record AcceptTermsRequest(@NotBlank String version) {

    public UserCommand.AcceptTermsCommand toCommand(String userId) {
        return new UserCommand.AcceptTermsCommand(
                new UserIdentifier(userId),
                new TermsVersion(version),
                Instant.now());
    }
}
