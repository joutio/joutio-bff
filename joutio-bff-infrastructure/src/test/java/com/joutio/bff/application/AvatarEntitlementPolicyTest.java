package com.joutio.bff.application;

import com.joutio.bff.application.problem.BffError;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.joutio.progression.domain.model.RewardCode;
import com.joutio.progression.domain.model.RewardGrant;
import com.joutio.progression.domain.model.RewardSource;
import com.joutio.progression.domain.model.PlayerRewards;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static com.joutio.bff.application.problem.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AvatarEntitlementPolicyTest {

    private final AvatarEntitlementPolicy policy =
            new AvatarEntitlementPolicy(new ObjectMapper());

    @Test
    void baseAvatarIsFree() {
        assertThatNoException().isThrownBy(() ->
                policy.assertCanSave("{\"style\":\"base\",\"backgroundColor\":\"#e4e4e7\"}", false, false));
    }

    @Test
    void micahRequiresRewardOrPremium() {
        assertThatThrownBy(() -> policy.assertCanSave("{\"style\":\"micah\"}", false, false))
                .is(problem(BffError.MICAH_LOCKED));

        assertThatNoException().isThrownBy(() ->
                policy.assertCanSave("{\"style\":\"micah\"}", false, true));
        assertThatNoException().isThrownBy(() ->
                policy.assertCanSave("{\"style\":\"micah\"}", true, false));
    }

    @Test
    void premiumOnlyStylesStillRequirePremium() {
        assertThatThrownBy(() -> policy.assertCanSave("{\"style\":\"notionists\"}", false, true))
                .is(problem(BffError.PREMIUM_REQUIRED));

        assertThatNoException().isThrownBy(() ->
                policy.assertCanSave("{\"style\":\"notionists\"}", true, true));
    }

    @Test
    void malformedAvatarIsRejected() {
        assertThatThrownBy(() -> policy.assertCanSave("not-json", false, false))
                .is(problem(BffError.INVALID_AVATAR_OPTIONS));
    }

    @Test
    void rewardEntityIsNotNeededForThePolicyItself() {
        var rewards = new PlayerRewards("u1", List.of(new RewardGrant(
                RewardCode.MICAH_AVATAR, RewardSource.BADGE, Instant.now())), 1);
        assertThatNoException().isThrownBy(() ->
                policy.assertCanSave("{\"style\":\"micah\"}", false, rewards.has(RewardCode.MICAH_AVATAR)));
    }
}
