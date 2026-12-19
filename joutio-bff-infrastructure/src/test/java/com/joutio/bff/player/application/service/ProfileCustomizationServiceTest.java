package com.joutio.bff.player.application.service;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.player.FakeProfileCustomizationPort;
import com.joutio.bff.player.domain.command.ProfileCustomizationCommand.EquipTitleCommand;
import com.joutio.bff.player.domain.command.ProfileCustomizationCommand.UpdateAvatarCommand;
import com.joutio.bff.player.domain.model.AvatarStyle;
import com.joutio.bff.player.domain.model.TitleKey;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerAvatarCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerEquippedTitleCommand;
import com.joutio.player.domain.model.AvatarOptions;
import com.joutio.progression.domain.identifier.TopicIdentifier;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.progression.domain.model.PlayerTitle;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletionException;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** La personnalisation chargée pour la commande la juge et rend la commande de player. */
class ProfileCustomizationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    private static final SessionPlayer PLAYER = TestSessions.player("u1");
    private static final AvatarOptions LORELEI = new AvatarOptions("{\"style\":\"lorelei\"}");

    private final FakeProfileCustomizationPort profiles = new FakeProfileCustomizationPort();
    private final ProfileCustomizationService edits = new ProfileCustomizationService(profiles);

    @Test
    void a_premium_style_is_worn_by_a_premium_player() {
        profiles.avatarStyle = Optional.of(AvatarStyle.LORELEI);

        UpdatePlayerAvatarCommand command =
                edits.update(new UpdateAvatarCommand(TestSessions.premium("u1"), LORELEI, NOW)).join();

        assertThat(command.avatarOptions()).isEqualTo(LORELEI);
        assertThat(command.updatedAt()).isEqualTo(NOW);
    }

    @Test
    void the_refusal_of_the_customization_reaches_the_caller() {
        profiles.avatarStyle = Optional.of(AvatarStyle.LORELEI);

        assertThatThrownBy(() -> edits.update(new UpdateAvatarCommand(PLAYER, LORELEI, NOW)).join())
                .isInstanceOf(CompletionException.class)
                .cause().is(problem(BffError.PREMIUM_REQUIRED));
    }

    @Test
    void an_earned_title_can_be_worn_and_another_is_refused() {
        profiles.unlockedTitles.add(new PlayerTitle(new TopicIdentifier("topic-1"), MasteryTier.OR));

        UpdatePlayerEquippedTitleCommand command =
                edits.equip(new EquipTitleCommand(PLAYER, new TitleKey("topic-1:OR"), NOW)).join();

        assertThat(command.equippedTitle()).isNotNull();
        assertThatThrownBy(() -> edits.equip(new EquipTitleCommand(PLAYER, new TitleKey("topic-1:PLATINE"), NOW)).join())
                .isInstanceOf(CompletionException.class)
                .cause().is(problem(BffError.TITLE_NOT_EARNED));
    }
}
