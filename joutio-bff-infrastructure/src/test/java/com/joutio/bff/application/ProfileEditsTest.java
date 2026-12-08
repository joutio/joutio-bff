package com.joutio.bff.application;

import com.joutio.bff.application.problem.BffError;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.User;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.command.PlayerProfileCommand.EditPlayerProfileCommand;
import com.joutio.player.domain.command.PlayerSettingsCommand.EditPlayerSettingsCommand;
import com.joutio.player.domain.model.PlayerProfilePatch;
import com.joutio.player.domain.model.PlayerSettingsPatch;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.progression.domain.model.PlayerRewards;
import com.joutio.progression.domain.model.PlayerUnlocks;
import com.joutio.progression.domain.model.RewardCode;
import com.joutio.progression.domain.model.RewardGrant;
import com.joutio.progression.domain.model.RewardSource;
import com.joutio.progression.domain.model.TitleUnlock;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.progression.domain.query.RewardQuery;
import com.joutio.theme.domain.model.TopicCategory;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static com.joutio.bff.application.problem.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ProfileEditsTest {

    private static final User FREE = new User("u1", "u1@joutio.test", java.util.Set.of(),
            java.time.Instant.parse("2026-01-01T00:00:00Z"), AccountStatus.ACTIVE, null, null, null, null, null, 1);

    private final QueryGateway queryGateway = mock(QueryGateway.class);
    private final Accounts accounts = mock(Accounts.class);
    private final AvatarEntitlementPolicy avatars = mock(AvatarEntitlementPolicy.class);
    private final ProfileEdits edits = new ProfileEdits(queryGateway, accounts, avatars);

    @Test
    void a_patch_without_avatar_or_title_is_sent_as_is() {
        PlayerProfilePatch patch = new PlayerProfilePatch("Nouveau", null, "", "FR", null, null);

        EditPlayerProfileCommand command = edits.profile("u1", patch).join();

        assertThat(command).isEqualTo(EditPlayerProfileCommand.of("u1", "u1", patch));
        verifyNoInteractions(queryGateway, accounts);
    }

    @Test
    void an_avatar_is_checked_against_the_account_premium_and_the_micah_reward() {
        when(accounts.current("u1")).thenReturn(CompletableFuture.completedFuture(FREE));
        rewards(new PlayerRewards("u1", List.of(new RewardGrant(RewardCode.MICAH_AVATAR, RewardSource.BADGE,
                Instant.now())), 1));

        edits.profile("u1", PlayerProfilePatch.avatarOptions("{\"style\":\"micah\"}")).join();

        verify(avatars).assertCanSave("{\"style\":\"micah\"}", false, true);
    }

    @Test
    void an_earned_title_can_be_worn() {
        unlocks(title(MasteryTier.FER), title(MasteryTier.OR));

        EditPlayerProfileCommand command = edits.profile("u1", PlayerProfilePatch.equippedTitle("topic-1:OR")).join();

        assertThat(command.patch().equippedTitle()).isEqualTo("topic-1:OR");
    }

    @Test
    void a_title_not_earned_is_refused() {
        unlocks(title(MasteryTier.FER));

        assertThatThrownBy(() -> edits.profile("u1", PlayerProfilePatch.equippedTitle("topic-1:PLATINE")).join())
                .isInstanceOf(CompletionException.class)
                .cause().is(problem(BffError.TITLE_NOT_EARNED));
    }

    @Test
    void a_malformed_title_is_refused_without_reading_progression() {
        assertThatThrownBy(() -> edits.profile("u1", PlayerProfilePatch.equippedTitle("topic-1")).join())
                .is(problem(BffError.INVALID_EQUIPPED_TITLE));
        verifyNoInteractions(queryGateway);
    }

    @Test
    void clearing_the_title_reads_nothing() {
        edits.profile("u1", PlayerProfilePatch.equippedTitle("")).join();

        verifyNoInteractions(queryGateway);
    }

    @Test
    void interests_are_sent_as_ordered_codes() {
        EditPlayerSettingsCommand command = ProfileEdits.settings("u1", new PlayerSettingsPatch(Language.EN, null, null),
                List.of(TopicCategory.HISTORY, TopicCategory.SCIENCE));

        assertThat(command).isEqualTo(EditPlayerSettingsCommand.of("u1", "u1",
                new PlayerSettingsPatch(Language.EN, List.of("HISTORY", "SCIENCE"), null)));
    }

    @Test
    void duplicated_interests_are_refused() {
        assertThatThrownBy(() -> ProfileEdits.settings("u1", new PlayerSettingsPatch(null, null, null),
                List.of(TopicCategory.HISTORY, TopicCategory.HISTORY)))
                .is(problem(BffError.INVALID_INTERESTS));
    }

    private void rewards(PlayerRewards rewards) {
        when(queryGateway.query(isA(RewardQuery.GetRewardsQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(rewards));
    }

    private void unlocks(TitleUnlock... titles) {
        when(queryGateway.query(isA(ProgressionQuery.GetUnlocksQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(new PlayerUnlocks("u1", List.of(titles), List.of())));
    }

    private static TitleUnlock title(MasteryTier tier) {
        return new TitleUnlock("u1", "topic-1", tier, Instant.parse("2026-11-15T10:00:00Z"));
    }
}
