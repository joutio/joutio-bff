package com.joutio.bff.application;

import com.joutio.bff.application.problem.BffError;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.command.PlayerProfileCommand.EditPlayerProfileCommand;
import com.joutio.player.domain.command.PlayerSettingsCommand.EditPlayerSettingsCommand;
import com.joutio.player.domain.model.PlayerProfilePatch;
import com.joutio.player.domain.model.PlayerSettingsPatch;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.progression.domain.model.PlayerRewards;
import com.joutio.progression.domain.model.PlayerTitle;
import com.joutio.progression.domain.model.PlayerUnlocks;
import com.joutio.progression.domain.model.RewardCode;
import com.joutio.progression.domain.model.TitleUnlock;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.progression.domain.query.RewardQuery;
import com.joutio.theme.domain.model.TopicCategory;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Prépare les correctifs du profil public et des réglages du joueur connecté ({@code edit-profile},
 * {@code edit-settings}) : {@code null} laisse un champ inchangé, une chaîne vide efface un champ facultatif. Le BFF ne
 * vérifie que ce que player ne connaît pas, en interrogeant le propriétaire : droit à l'avatar (Premium du compte,
 * récompense), titre réellement débloqué (progression), centres d'intérêt connus (theme).
 */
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

    public CompletableFuture<EditPlayerProfileCommand> profile(String userId, PlayerProfilePatch patch) {
        CompletableFuture<Void> title = title(userId, patch.equippedTitle());
        return avatar(userId, patch.avatarOptions())
                .thenCombine(title, (_, _) -> EditPlayerProfileCommand.of(userId, userId, patch));
    }

    public static EditPlayerSettingsCommand settings(String userId, PlayerSettingsPatch patch,
                                                     List<TopicCategory> interests) {
        PlayerSettingsPatch checked = interests == null ? patch
                : new PlayerSettingsPatch(patch.language(), validateInterests(interests), patch.autoTrainOnTimeout());
        return EditPlayerSettingsCommand.of(userId, userId, checked);
    }

    /** Codes ordonnés (le premier est l'univers principal), trois au plus, sans doublon. */
    public static List<String> validateInterests(List<TopicCategory> interests) {
        if (interests.size() > 3) {
            throw BffError.INVALID_INTERESTS.problem("At most 3 interests are allowed");
        }
        LinkedHashSet<TopicCategory> unique = new LinkedHashSet<>(interests);
        if (unique.size() != interests.size()) {
            throw BffError.INVALID_INTERESTS.problem("Interest codes must be unique");
        }
        return unique.stream().map(Enum::name).toList();
    }

    private CompletableFuture<Void> avatar(String userId, String avatarOptions) {
        if (avatarOptions == null || avatarOptions.isBlank()) {
            return CompletableFuture.completedFuture(null);
        }
        CompletableFuture<PlayerRewards> rewards = queryGateway.query(new RewardQuery.GetPlayerRewardsQuery(userId),
                        QueryResponseTypes.instanceOf(PlayerRewards.class))
                .thenApply(found -> found == null ? PlayerRewards.empty(userId) : found);
        return accounts.current(userId).thenCombine(rewards, (account, granted) -> {
            avatars.assertCanSave(avatarOptions, account.premium(clock.instant()), granted.has(RewardCode.MICAH_AVATAR));
            return null;
        });
    }

    /** Un titre porté doit être débloqué : son palier figure parmi les déblocages datés du joueur. */
    private CompletableFuture<Void> title(String userId, String titleKey) {
        if (titleKey == null || titleKey.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        PlayerTitle title = PlayerTitle.parse(titleKey)
                .orElseThrow(() -> BffError.INVALID_EQUIPPED_TITLE.problem().with("titleKey", titleKey));
        return queryGateway.query(new ProgressionQuery.GetUnlocksQuery(userId),
                        QueryResponseTypes.instanceOf(PlayerUnlocks.class))
                .thenAccept(unlocks -> {
                    List<TitleUnlock> topicTitles = (unlocks == null ? PlayerUnlocks.empty(userId) : unlocks).titles()
                            .stream()
                            .filter(unlock -> unlock.topicId().equals(title.topicId()))
                            .toList();
                    if (topicTitles.stream().noneMatch(unlock -> unlock.tier() == title.tier())) {
                        String reached = topicTitles.stream()
                                .map(TitleUnlock::tier)
                                .max(Comparator.naturalOrder())
                                .map(MasteryTier::name)
                                .orElse("NONE");
                        throw BffError.TITLE_NOT_EARNED.problem().with("titleKey", titleKey)
                                .with("reachedGrade", reached);
                    }
                });
    }
}
