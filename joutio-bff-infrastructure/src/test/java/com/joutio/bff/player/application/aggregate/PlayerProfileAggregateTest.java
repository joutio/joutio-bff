package com.joutio.bff.player.application.aggregate;

import com.joutio.bff.player.domain.model.AvatarStyle;
import com.joutio.bff.player.domain.model.PlayerProfileSnapshot;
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
import java.util.Set;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Droits d'avatar, titres débloqués et blocage, jugés sur l'état lu du profil. */
class PlayerProfileAggregateTest {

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
        PlayerProfileAggregate profile = withTitles(title(MasteryTier.FER), title(MasteryTier.OR));

        UpdatePlayerEquippedTitleCommand command = profile.equipTitle(new TitleKey("topic-1:OR"), NOW);

        assertThat(command.equippedTitle()).isEqualTo(new EquippedTitle(
                new com.joutio.player.domain.identifier.TopicIdentifier("topic-1"),
                new TitleTier("OR")));
    }

    @Test
    void a_title_not_earned_is_refused() {
        PlayerProfileAggregate profile = withTitles(title(MasteryTier.FER));

        assertThatThrownBy(() -> profile.equipTitle(new TitleKey("topic-1:PLATINE"), NOW))
                .is(problem(BffError.TITLE_NOT_EARNED));
    }

    @Test
    void no_key_removes_the_title() {
        UpdatePlayerEquippedTitleCommand command = withTitles().equipTitle(null, NOW);

        assertThat(command.equippedTitle()).isNull();
    }

    @Test
    void a_player_in_a_block_relation_is_unavailable() {
        PlayerIdentifier other = new PlayerIdentifier("other");
        PlayerProfileAggregate profile = PlayerProfileAggregate.from(
                new PlayerProfileSnapshot(PLAYER, false, List.of(), Set.of(other)));

        assertThatThrownBy(() -> profile.requireNotBlockedWith(other)).is(problem(BffError.PLAYER_UNAVAILABLE));
        assertThatNoException().isThrownBy(() -> profile.requireNotBlockedWith(new PlayerIdentifier("someone-else")));
    }

    private static PlayerProfileAggregate profile(boolean micahRewarded) {
        return PlayerProfileAggregate.from(new PlayerProfileSnapshot(PLAYER, micahRewarded, List.of(), Set.of()));
    }

    private static PlayerProfileAggregate withTitles(PlayerTitle... titles) {
        return PlayerProfileAggregate.from(new PlayerProfileSnapshot(PLAYER, false, List.of(titles), Set.of()));
    }

    private static PlayerTitle title(MasteryTier tier) {
        return new PlayerTitle(new TopicIdentifier("topic-1"), tier);
    }
}
