package com.joutio.bff.application.service.player;

import org.jmolecules.ddd.annotation.Service;
import com.joutio.bff.application.service.account.Accounts;
import com.joutio.bff.application.policy.AvatarEntitlementPolicy;

import com.joutio.bff.domain.exception.BffError;
import com.joutio.identity.domain.model.PremiumRules;
import com.joutio.identity.domain.query.UserAccount;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerAvatarCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerEquippedTitleCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.identifier.TopicIdentifier;
import com.joutio.player.domain.model.AvatarOptions;
import com.joutio.player.domain.model.EquippedTitle;
import com.joutio.player.domain.model.TitleTier;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.progression.domain.model.PlayerTitle;
import com.joutio.progression.domain.model.RewardCode;
import com.joutio.progression.domain.query.PlayerRewards;
import com.joutio.progression.domain.query.PlayerUnlocks;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.progression.domain.query.RewardQuery;
import com.joutio.progression.domain.query.TitleUnlock;
import org.axonframework.queryhandling.QueryGateway;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Prépare les commandes du profil que player ne peut pas juger seul ({@code update-avatar},
 * {@code update-equipped-title}), en interrogeant le propriétaire de la donnée : droit à l'avatar (Premium du compte,
 * récompense de progression), titre réellement débloqué (progression).
 */
@Component
@Service
public class ProfileEdits {

    private final QueryGateway queryGateway;
    private final Accounts accounts;
    private final AvatarEntitlementPolicy avatars;
    private final Clock clock;

    public ProfileEdits(QueryGateway queryGateway, Accounts accounts, AvatarEntitlementPolicy avatars) {
        this.queryGateway = queryGateway;
        this.accounts = accounts;
        this.avatars = avatars;
        this.clock = Clock.systemUTC();
    }

    /** Un avatar absent ou vide l'efface ; un style réservé exige le Premium ou la récompense. */
    public CompletableFuture<UpdatePlayerAvatarCommand> avatar(String userId, @Nullable String avatarOptions) {
        PlayerIdentifier playerId = new PlayerIdentifier(userId);
        if (avatarOptions == null || avatarOptions.isBlank()) {
            UpdatePlayerAvatarCommand cleared = UpdatePlayerAvatarCommand.of(playerId, playerId, null, Instant.now());
            return CompletableFuture.completedFuture(cleared);
        }
        CompletableFuture<PlayerRewards> rewards = queryGateway.query(
                new RewardQuery.GetRewardsQuery(progressionPlayer(userId)),
                QueryResponseTypes.instanceOf(PlayerRewards.class));
        return accounts.current(userId).thenCombine(rewards, (account, granted) -> {
            avatars.assertCanSave(avatarOptions, premium(account), micahUnlocked(granted));
            return UpdatePlayerAvatarCommand.of(playerId, playerId, new AvatarOptions(avatarOptions), Instant.now());
        });
    }

    /** Un titre absent l'ôte ; un titre porté doit être débloqué : son palier figure parmi les déblocages du joueur. */
    public CompletableFuture<UpdatePlayerEquippedTitleCommand> equippedTitle(String userId, @Nullable String titleKey) {
        PlayerIdentifier playerId = new PlayerIdentifier(userId);
        if (titleKey == null || titleKey.isBlank()) {
            UpdatePlayerEquippedTitleCommand removed =
                    UpdatePlayerEquippedTitleCommand.of(playerId, playerId, null, Instant.now());
            return CompletableFuture.completedFuture(removed);
        }
        PlayerTitle title = PlayerTitle.parse(titleKey)
                .orElseThrow(() -> BffError.INVALID_EQUIPPED_TITLE.problem().with("titleKey", titleKey));
        return queryGateway.query(
                        new ProgressionQuery.GetUnlocksQuery(progressionPlayer(userId)),
                        QueryResponseTypes.instanceOf(PlayerUnlocks.class))
                .thenApply(unlocks -> {
                    requireUnlocked(unlocks, title, titleKey);
                    EquippedTitle equipped = new EquippedTitle(
                            new TopicIdentifier(title.topicId().value()),
                            new TitleTier(title.tier().name()));
                    return UpdatePlayerEquippedTitleCommand.of(playerId, playerId, equipped, Instant.now());
                });
    }

    private static com.joutio.progression.domain.identifier.PlayerIdentifier progressionPlayer(String userId) {
        return new com.joutio.progression.domain.identifier.PlayerIdentifier(userId);
    }

    private boolean premium(@Nullable UserAccount account) {
        if (account == null || account.premium() == null) {
            return false;
        }
        UserAccount.Premium premium = account.premium();
        return PremiumRules.isActive(premium.source(), premium.premiumUntil(), clock.instant());
    }

    private static boolean micahUnlocked(@Nullable PlayerRewards rewards) {
        if (rewards == null) {
            return false;
        }
        return rewards.rewards().stream().anyMatch(grant -> grant.code() == RewardCode.MICAH_AVATAR);
    }

    private static void requireUnlocked(@Nullable PlayerUnlocks unlocks, PlayerTitle title, String titleKey) {
        List<TitleUnlock> topicTitles = List.of();
        if (unlocks != null) {
            topicTitles = unlocks.titles()
                    .stream()
                    .filter(unlock -> unlock.topicId().equals(title.topicId()))
                    .toList();
        }
        boolean unlocked = topicTitles.stream().anyMatch(unlock -> unlock.tier() == title.tier());
        if (unlocked) {
            return;
        }
        String reached = topicTitles.stream()
                .map(TitleUnlock::tier)
                .max(Comparator.naturalOrder())
                .map(MasteryTier::name)
                .orElse("NONE");
        throw BffError.TITLE_NOT_EARNED.problem()
                .with("titleKey", titleKey)
                .with("reachedGrade", reached);
    }
}
