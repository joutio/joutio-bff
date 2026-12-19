package com.joutio.bff.catalog.infrastructure.in.declaration.player;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.catalog.infrastructure.in.declaration.player.request.EquipTitleRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.player.request.UpdateAvatarRequest;
import com.joutio.bff.player.domain.command.ProfileCustomizationCommand.EquipTitleCommand;
import com.joutio.bff.player.domain.command.ProfileCustomizationCommand.UpdateAvatarCommand;
import com.joutio.bff.player.domain.model.TitleKey;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Les corps du profil deviennent des commandes typées, sans rien lire. */
class ProfileCatalogTest {

    private static final Instant AT = Instant.parse("2026-12-01T10:00:00Z");

    @Test
    void a_title_key_becomes_the_title_to_wear() {
        EquipTitleCommand command = new EquipTitleRequest("topic-1:OR").toCommand(TestSessions.player("u1"), AT);

        assertThat(command.playerId()).isEqualTo(new PlayerIdentifier("u1"));
        assertThat(command.title()).isEqualTo(new TitleKey("topic-1:OR"));
        assertThat(command.at()).isEqualTo(AT);
    }

    @Test
    void a_blank_title_key_removes_the_title() {
        assertThat(new EquipTitleRequest(" ").toCommand(TestSessions.player("u1"), AT).title()).isNull();
    }

    @Test
    void a_malformed_title_key_is_refused() {
        assertThatThrownBy(() -> new EquipTitleRequest("topic-1").toCommand(TestSessions.player("u1"), AT))
                .is(problem(BffError.INVALID_EQUIPPED_TITLE));
    }

    @Test
    void blank_avatar_options_clear_the_avatar() {
        UpdateAvatarCommand command = new UpdateAvatarRequest("").toCommand(TestSessions.player("u1"), AT);

        assertThat(command.avatarOptions()).isNull();
    }
}
