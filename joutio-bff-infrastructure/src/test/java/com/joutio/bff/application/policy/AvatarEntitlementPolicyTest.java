package com.joutio.bff.application.policy;

import com.joutio.bff.domain.exception.BffError;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static com.joutio.bff.domain.exception.ProblemConditions.problem;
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

}
