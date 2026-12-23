package com.joutio.bff.admin.user;

import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.model.ModerationTerm;
import com.joutio.identity.domain.model.PremiumSource;
import jakarta.validation.constraints.Positive;
import org.jspecify.annotations.Nullable;

/**
 * Corps de {@code PUT /api/admin/users/{userId}/premium} : un droit manuel (support, testeurs, gestes commerciaux) pour
 * une durée en jours, absente pour un droit sans échéance.
 */
public record GrantPremiumRequest(@Nullable @Positive Integer durationDays) {

    public UserCommand.GrantPremiumCommand toCommand(UserIdentifier userId, UserPremiumIdentifier premiumId,
                                                     UserIdentifier adminId) {
        return new UserCommand.GrantPremiumCommand(
                userId,
                premiumId,
                PremiumSource.MANUAL,
                ModerationTerm.ofDays(durationDays),
                adminId);
    }
}
