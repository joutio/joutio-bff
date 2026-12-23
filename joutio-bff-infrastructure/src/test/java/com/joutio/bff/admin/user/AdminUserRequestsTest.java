package com.joutio.bff.admin.user;

import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.identity.domain.identifier.UserSuspensionIdentifier;
import com.joutio.identity.domain.model.UserSuspensionReason;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/** Les corps des actions de la console sur un compte : une durée, jamais un instant, qu'identity date. */
class AdminUserRequestsTest {

    private static final UserIdentifier ADA = new UserIdentifier("ada");
    private static final UserIdentifier ADMIN = new UserIdentifier("admin");

    @Test
    void a_suspension_lasts_its_hours_or_has_no_end() {
        UserSuspensionReason reason = UserSuspensionReason.values()[0];
        UserSuspensionIdentifier suspensionId = new UserSuspensionIdentifier("s1");

        UserCommand.SuspendUserCommand timed = new SuspendUserRequest(reason, " ", 48)
                .toCommand(ADA, suspensionId, ADMIN);
        UserCommand.SuspendUserCommand unlimited = new SuspendUserRequest(reason, null, null)
                .toCommand(ADA, suspensionId, ADMIN);

        assertThat(timed.term().duration()).isEqualTo(Duration.ofHours(48));
        assertThat(timed.note()).isNull();
        assertThat(timed.requestedBy()).isEqualTo(ADMIN);
        assertThat(unlimited.term().duration()).isNull();
    }

    @Test
    void a_premium_grant_lasts_its_days() {
        UserCommand.GrantPremiumCommand command = new GrantPremiumRequest(30)
                .toCommand(ADA, new UserPremiumIdentifier("p1"), ADMIN);

        assertThat(command.term().duration()).isEqualTo(Duration.ofDays(30));
        assertThat(command.requestedBy()).isEqualTo(ADMIN);
    }
}
