package com.joutio.bff.player.application.aggregate;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.player.domain.command.ProfileCustomizationCommand.EquipTitleCommand;
import com.joutio.bff.player.domain.command.ProfileCustomizationCommand.UpdateAvatarCommand;
import com.joutio.bff.player.domain.model.AvatarStyle;
import com.joutio.bff.player.domain.model.TitleKey;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerAvatarCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerEquippedTitleCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.AvatarOptions;
import com.joutio.player.domain.model.EquippedTitle;
import com.joutio.player.domain.model.TitleTier;
import com.joutio.progression.domain.identifier.TopicIdentifier;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.progression.domain.model.PlayerTitle;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Droit à un style d'avatar (récompense, Premium) et titres débloqués, jugés sur la commande. */
class ProfileCustomizationTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final AvatarOptions OPTIONS = new AvatarOptions("{}");

    @Test
    void the_base_avatar_is_free() {
        assertThatNoException().isThrownBy(() -> avatar(false, false, AvatarStyle.BASE).handle(update(OPTIONS)));
    }

    @Test
    void micah_requires_the_reward_or_premium() {
        assertThatThrownBy(() -> avatar(false, false, AvatarStyle.MICAH).handle(update(OPTIONS)))
                .is(problem(BffError.MICAH_LOCKED));
        assertThatNoException().isThrownBy(() -> avatar(false, true, AvatarStyle.MICAH).handle(update(OPTIONS)));
        assertThatNoException().isThrownBy(() -> avatar(true, false, AvatarStyle.MICAH).handle(update(OPTIONS)));
    }

    @Test
    void premium_only_styles_still_require_premium() {
        assertThatThrownBy(() -> avatar(false, true, AvatarStyle.NOTIONISTS).handle(update(OPTIONS)))
                .is(problem(BffError.PREMIUM_REQUIRED));
        assertThatNoException().isThrownBy(() -> avatar(true, true, AvatarStyle.NOTIONISTS).handle(update(OPTIONS)));
    }

    @Test
    void unreadable_options_are_refused() {
        ProfileCustomization unreadable = ProfileCustomization.restore(PLAYER, true, true, List.of(), Optional.empty());

        assertThatThrownBy(() -> unreadable.handle(update(OPTIONS)))
                .is(problem(BffError.INVALID_AVATAR_OPTIONS));
    }

    @Test
    void the_avatar_is_changed_at_the_instant_of_the_command() {
        UpdatePlayerAvatarCommand command = avatar(false, false, AvatarStyle.BASE).handle(update(OPTIONS));

        assertThat(command.avatarOptions()).isEqualTo(OPTIONS);
        assertThat(command.updatedAt()).isEqualTo(NOW);
    }

    @Test
    void no_options_clear_the_avatar() {
        UpdatePlayerAvatarCommand command = withTitles().handle(update(null));

        assertThat(command.avatarOptions()).isNull();
    }

    @Test
    void an_earned_title_can_be_worn() {
        ProfileCustomization profile = withTitles(title(MasteryTier.FER), title(MasteryTier.OR));

        UpdatePlayerEquippedTitleCommand command = profile.handle(equip(new TitleKey("topic-1:OR")));

        assertThat(command.equippedTitle()).isEqualTo(new EquippedTitle(
                new com.joutio.player.domain.identifier.TopicIdentifier("topic-1"),
                new TitleTier("OR")));
    }

    @Test
    void a_title_not_earned_is_refused() {
        ProfileCustomization profile = withTitles(title(MasteryTier.FER));

        assertThatThrownBy(() -> profile.handle(equip(new TitleKey("topic-1:PLATINE"))))
                .is(problem(BffError.TITLE_NOT_EARNED));
    }

    @Test
    void no_key_removes_the_title() {
        UpdatePlayerEquippedTitleCommand command = withTitles().handle(equip(null));

        assertThat(command.equippedTitle()).isNull();
    }

    private static UpdateAvatarCommand update(@Nullable AvatarOptions options) {
        return new UpdateAvatarCommand(TestSessions.player(PLAYER.value()), options, NOW);
    }

    private static EquipTitleCommand equip(@Nullable TitleKey title) {
        return new EquipTitleCommand(TestSessions.player(PLAYER.value()), title, NOW);
    }

    private static ProfileCustomization avatar(boolean premium, boolean micahRewarded, AvatarStyle style) {
        return ProfileCustomization.restore(PLAYER, premium, micahRewarded, List.of(), Optional.of(style));
    }

    private static ProfileCustomization withTitles(PlayerTitle... titles) {
        return ProfileCustomization.restore(PLAYER, false, false, List.of(titles), Optional.empty());
    }

    private static PlayerTitle title(MasteryTier tier) {
        return new PlayerTitle(new TopicIdentifier("topic-1"), tier);
    }
}
