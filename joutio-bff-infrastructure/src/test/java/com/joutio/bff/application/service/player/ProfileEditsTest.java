package com.joutio.bff.application.service.player;

import com.joutio.bff.application.service.account.Accounts;
import com.joutio.bff.application.policy.AvatarEntitlementPolicy;

import com.joutio.bff.domain.exception.BffError;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.model.AccountStatus;
import com.joutio.identity.domain.model.EmailAddress;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerAvatarCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerEquippedTitleCommand;
import com.joutio.player.domain.model.EquippedTitle;
import com.joutio.player.domain.model.TitleTier;
import com.joutio.progression.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.identifier.TopicIdentifier;
import com.joutio.progression.domain.model.Badge;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.progression.domain.model.RewardCode;
import com.joutio.progression.domain.query.PlayerRewards;
import com.joutio.progression.domain.query.PlayerUnlocks;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.progression.domain.query.RewardGrant;
import com.joutio.progression.domain.query.RewardQuery;
import com.joutio.progression.domain.query.TitleUnlock;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static com.joutio.bff.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ProfileEditsTest {

    private static final UserAccount FREE = new UserAccount(
            new UserIdentifier("u1"),
            new EmailAddress("u1@joutio.test"),
            Set.of(),
            Instant.parse("2026-01-01T00:00:00Z"),
            AccountStatus.ACTIVE,
            null,
            null,
            null,
            null,
            null,
            1);

    private final QueryGateway queryGateway = mock(QueryGateway.class);
    private final Accounts accounts = mock(Accounts.class);
    private final AvatarEntitlementPolicy avatars = mock(AvatarEntitlementPolicy.class);
    private final ProfileEdits edits = new ProfileEdits(queryGateway, accounts, avatars);

    @Test
    void clearing_the_avatar_reads_nothing() {
        UpdatePlayerAvatarCommand command = edits.avatar("u1", "").join();

        assertThat(command.avatarOptions()).isNull();
        verifyNoInteractions(queryGateway, accounts);
    }

    @Test
    void an_avatar_is_checked_against_the_account_premium_and_the_micah_reward() {
        when(accounts.current("u1")).thenReturn(CompletableFuture.completedFuture(FREE));
        PlayerRewards rewards = new PlayerRewards(
                new PlayerIdentifier("u1"),
                List.of(new RewardGrant(RewardCode.MICAH_AVATAR, Badge.FIRST_WIN, Instant.now())),
                1);
        when(queryGateway.query(isA(RewardQuery.GetRewardsQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(rewards));

        edits.avatar("u1", "{\"style\":\"micah\"}").join();

        verify(avatars).assertCanSave("{\"style\":\"micah\"}", false, true);
    }

    @Test
    void an_earned_title_can_be_worn() {
        unlocks(title(MasteryTier.FER), title(MasteryTier.OR));

        UpdatePlayerEquippedTitleCommand command = edits.equippedTitle("u1", "topic-1:OR").join();

        assertThat(command.equippedTitle()).isEqualTo(new EquippedTitle(
                new com.joutio.player.domain.identifier.TopicIdentifier("topic-1"),
                new TitleTier("OR")));
    }

    @Test
    void a_title_not_earned_is_refused() {
        unlocks(title(MasteryTier.FER));

        assertThatThrownBy(() -> edits.equippedTitle("u1", "topic-1:PLATINE").join())
                .isInstanceOf(CompletionException.class)
                .cause().is(problem(BffError.TITLE_NOT_EARNED));
    }

    @Test
    void a_malformed_title_is_refused_without_reading_progression() {
        assertThatThrownBy(() -> edits.equippedTitle("u1", "topic-1").join())
                .is(problem(BffError.INVALID_EQUIPPED_TITLE));
        verifyNoInteractions(queryGateway);
    }

    @Test
    void clearing_the_title_reads_nothing() {
        UpdatePlayerEquippedTitleCommand command = edits.equippedTitle("u1", "").join();

        assertThat(command.equippedTitle()).isNull();
        verifyNoInteractions(queryGateway);
    }

    @SuppressWarnings("unchecked")
    private void unlocks(TitleUnlock... titles) {
        PlayerUnlocks unlocks = new PlayerUnlocks(new PlayerIdentifier("u1"), List.of(titles), List.of());
        when(queryGateway.query(isA(ProgressionQuery.GetUnlocksQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(unlocks));
    }

    private static TitleUnlock title(MasteryTier tier) {
        return new TitleUnlock(
                new PlayerIdentifier("u1"),
                new TopicIdentifier("topic-1"),
                tier,
                Instant.parse("2026-11-15T10:00:00Z"));
    }
}
