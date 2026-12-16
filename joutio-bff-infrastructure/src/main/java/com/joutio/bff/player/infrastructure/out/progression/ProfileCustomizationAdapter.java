package com.joutio.bff.player.infrastructure.out.progression;

import com.joutio.bff.player.application.aggregate.ProfileCustomization;
import com.joutio.bff.player.application.port.out.ProfileCustomizationPort;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.model.PlayerTitle;
import com.joutio.progression.domain.model.RewardCode;
import com.joutio.progression.domain.query.PlayerRewards;
import com.joutio.progression.domain.query.PlayerUnlocks;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.progression.domain.query.RewardQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Compose la personnalisation d'un profil par le bus de requêtes de progression, en parallèle : récompenses et titres
 * débloqués. Une progression absente ne débloque rien.
 */
@Component
@SecondaryAdapter
public class ProfileCustomizationAdapter implements ProfileCustomizationPort {

    private final QueryGateway queryGateway;

    public ProfileCustomizationAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<ProfileCustomization> customization(PlayerIdentifier playerId) {
        com.joutio.progression.domain.identifier.PlayerIdentifier progressionPlayer =
                new com.joutio.progression.domain.identifier.PlayerIdentifier(playerId.value());
        CompletableFuture<@Nullable PlayerRewards> rewards = queryGateway.query(
                new RewardQuery.GetRewardsQuery(progressionPlayer),
                QueryResponseTypes.instanceOf(PlayerRewards.class));
        CompletableFuture<@Nullable PlayerUnlocks> unlocks = queryGateway.query(
                new ProgressionQuery.GetUnlocksQuery(progressionPlayer),
                QueryResponseTypes.instanceOf(PlayerUnlocks.class));
        return rewards.thenCombine(unlocks, (rewarded, unlocked) -> ProfileCustomization.restore(
                playerId,
                micahRewarded(rewarded),
                titlesOf(unlocked)));
    }

    private static boolean micahRewarded(@Nullable PlayerRewards rewards) {
        if (rewards == null) {
            return false;
        }
        return rewards.rewards().stream().anyMatch(grant -> grant.code() == RewardCode.MICAH_AVATAR);
    }

    private static List<PlayerTitle> titlesOf(@Nullable PlayerUnlocks unlocks) {
        if (unlocks == null) {
            return List.of();
        }
        return unlocks.titles().stream()
                .map(unlock -> new PlayerTitle(unlock.topicId(), unlock.tier()))
                .toList();
    }
}
