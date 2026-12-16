package com.joutio.bff.player.application.aggregate;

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
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Droits d'avatar et titres débloqués, jugés sur la personnalisation lue chez progression. */
class ProfileCustomizationTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    private static final PlayerIdentifier PLAYER = new PlayerIdentifier("u1");
    private static final AvatarOptions OPTIONS = new AvatarOptions("{}");

    @Test
    void the_base_avatar_is_free() {
        assertThatNoException().isThrownBy(() -> profile(false).changeAvatar(OPTIONS, Optional.of(AvatarStyle.BASE), false, NOW));
    }

    @Test
    void micah_requires_the_reward_or_premium() {
        assertThatThrownBy(() -> profile(false).changeAvatar(OPTIONS, Optional.of(AvatarStyle.MICAH), false, NOW))
                .is(problem(BffError.MICAH_LOCKED));
        assertThatNoException().isThrownBy(() -> profile(true).changeAvatar(OPTIONS, Optional.of(AvatarStyle.MICAH), false, NOW));
        assertThatNoException().isThrownBy(() -> profile(false).changeAvatar(OPTIONS, Optional.of(AvatarStyle.MICAH), true, NOW));
    }

    @Test
    void premium_only_styles_still_require_premium() {
        assertThatThrownBy(() -> profile(true).changeAvatar(OPTIONS, Optional.of(AvatarStyle.NOTIONISTS), false, NOW))
                .is(problem(BffError.PREMIUM_REQUIRED));
        assertThatNoException().isThrownBy(() -> profile(true).changeAvatar(OPTIONS, Optional.of(AvatarStyle.NOTIONISTS), true, NOW));
    }

    @Test
    void unreadable_options_are_refused() {
        assertThatThrownBy(() -> profile(true).changeAvatar(OPTIONS, Optional.empty(), true, NOW))
                .is(problem(BffError.INVALID_AVATAR_OPTIONS));
    }

    @Test
    void no_options_clear_the_avatar() {
        UpdatePlayerAvatarCommand command = profile(false).changeAvatar(null, Optional.empty(), false, NOW);

        assertThat(command.avatarOptions()).isNull();
    }

    @Test
    void an_earned_title_can_be_worn() {
        ProfileCustomization profile = withTitles(title(MasteryTier.FER), title(MasteryTier.OR));

        UpdatePlayerEquippedTitleCommand command = profile.equipTitle(new TitleKey("topic-1:OR"), NOW);

        assertThat(command.equippedTitle()).isEqualTo(new EquippedTitle(
                new com.joutio.player.domain.identifier.TopicIdentifier("topic-1"),
                new TitleTier("OR")));
    }

    @Test
    void a_title_not_earned_is_refused() {
        ProfileCustomization profile = withTitles(title(MasteryTier.FER));

        assertThatThrownBy(() -> profile.equipTitle(new TitleKey("topic-1:PLATINE"), NOW))
                .is(problem(BffError.TITLE_NOT_EARNED));
    }

    @Test
    void no_key_removes_the_title() {
        UpdatePlayerEquippedTitleCommand command = withTitles().equipTitle(null, NOW);

        assertThat(command.equippedTitle()).isNull();
    }

    private static ProfileCustomization profile(boolean micahRewarded) {
        return ProfileCustomization.restore(PLAYER, micahRewarded, List.of());
    }

    private static ProfileCustomization withTitles(PlayerTitle... titles) {
        return ProfileCustomization.restore(PLAYER, false, List.of(titles));
    }

    private static PlayerTitle title(MasteryTier tier) {
        return new PlayerTitle(new TopicIdentifier("topic-1"), tier);
    }
}
