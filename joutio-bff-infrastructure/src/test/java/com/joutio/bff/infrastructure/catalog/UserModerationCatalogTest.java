package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.command.Caller;
import com.joutio.bff.application.problem.BffProblem;
import com.joutio.identity.domain.command.UserCommand;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.ModerationNote;
import com.joutio.identity.domain.model.UserSuspensionReason;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserModerationCatalogTest {

    private static final Caller ADMIN = new Caller("admin-1", true);

    private final UserModerationCatalog catalog = new UserModerationCatalog();

    @Test
    void account_moderation_is_reserved_to_administrators() {
        assertThat(catalog.suspendUser().adminOnly()).isTrue();
        assertThat(catalog.reinstateUser().adminOnly()).isTrue();
        assertThat(catalog.grantPremium().adminOnly()).isTrue();
        assertThat(catalog.revokePremium().adminOnly()).isTrue();
        assertThat(catalog.resolveUserReport().adminOnly()).isTrue();
    }

    @Test
    void a_temporary_suspension_ends_after_its_duration() {
        Object command = catalog.suspendUser().command(ADMIN, new UserModerationCatalog.SuspendUserRequest("u1",
                UserSuspensionReason.HARASSMENT, "  Insultes  ", 7 * 24, false))
                .toCompletableFuture().join();

        UserCommand.SuspendUserCommand suspend = (UserCommand.SuspendUserCommand) command;
        assertThat(suspend.requestedBy()).isEqualTo(new UserIdentifier("admin-1"));
        assertThat(suspend.note()).isEqualTo(new ModerationNote("Insultes"));
        assertThat(Duration.between(suspend.suspendedAt(), suspend.suspendedUntil())).isEqualTo(Duration.ofDays(7));
    }

    @Test
    void a_permanent_suspension_has_no_end_and_no_duration() {
        Instant now = Instant.now();
        assertThat(UserModerationCatalog.suspensionEnd(now, new UserModerationCatalog.SuspendUserRequest("u1",
                UserSuspensionReason.HARASSMENT, null, null, true))).isNull();
        assertThatThrownBy(() -> UserModerationCatalog.suspensionEnd(now, new UserModerationCatalog.SuspendUserRequest(
                "u1", UserSuspensionReason.HARASSMENT, null, 24, true)))
                .isInstanceOf(BffProblem.class);
        assertThatThrownBy(() -> UserModerationCatalog.suspensionEnd(now, new UserModerationCatalog.SuspendUserRequest(
                "u1", UserSuspensionReason.HARASSMENT, null, 3651 * 24, false)))
                .isInstanceOf(BffProblem.class);
    }
}
