package com.joutio.bff.screen.shared;

import com.joutio.player.domain.model.AvatarStyle;
import com.joutio.player.domain.model.AvatarTraits;
import com.joutio.player.domain.model.PlayerAvatar;
import com.joutio.progression.domain.model.Badge;
import org.junit.jupiter.api.Test;

import static com.joutio.bff.screen.ScreenFixtures.badges;
import static com.joutio.bff.screen.ScreenFixtures.locker;
import static com.joutio.bff.screen.ScreenFixtures.rewards;
import static org.assertj.core.api.Assertions.assertThat;

/** La carte Micah : le badge qui la débloque, la récompense, et le style porté. */
class MicahRewardItemTest {

    @Test
    void a_locked_reward_shows_the_progress_of_its_badge() {
        MicahRewardItem micah = MicahRewardItem.of(badges(3, false), rewards("me", false), locker("me", null, null));

        assertThat(micah.badge().code()).isEqualTo(Badge.ASSIDUITY_BRONZE);
        assertThat(micah.badge().progress()).isEqualTo(3);
        assertThat(micah.unlocked()).isFalse();
        assertThat(micah.worn()).isFalse();
    }

    @Test
    void an_unlocked_reward_is_worn_when_the_locker_wears_the_micah_style() {
        PlayerAvatar avatar = new PlayerAvatar(AvatarStyle.MICAH, AvatarTraits.none());

        MicahRewardItem micah = MicahRewardItem.of(badges(7, true), rewards("me", true), locker("me", avatar, null));

        assertThat(micah.unlocked()).isTrue();
        assertThat(micah.worn()).isTrue();
    }
}
