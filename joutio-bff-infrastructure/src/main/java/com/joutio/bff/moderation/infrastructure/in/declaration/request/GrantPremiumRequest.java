package com.joutio.bff.moderation.infrastructure.in.declaration.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.model.PremiumSource;
import jakarta.validation.constraints.NotBlank;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

/** Corps de {@code grant-premium} : {@code premiumUntil} absent, sans échéance. */
public record GrantPremiumRequest(@NotBlank String userId, @Nullable Instant premiumUntil) {

    /** Support, testeurs, gestes commerciaux : source {@code MANUAL}. */
    public UserCommand.GrantPremiumCommand toCommand(SessionPlayer admin) {
        return new UserCommand.GrantPremiumCommand(
                new UserIdentifier(userId),
                new UserPremiumIdentifier(UUID.randomUUID().toString()),
                PremiumSource.MANUAL,
                premiumUntil,
                admin.userId(),
                Instant.now());
    }
}
