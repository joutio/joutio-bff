package com.joutio.bff.player.infrastructure.out.customization;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.joutio.bff.player.application.aggregate.ProfileCustomization;
import com.joutio.bff.player.application.port.out.ProfileCustomizationPort;
import com.joutio.bff.player.domain.command.ProfileCustomizationCommand.EquipTitleCommand;
import com.joutio.bff.player.domain.command.ProfileCustomizationCommand.UpdateAvatarCommand;
import com.joutio.bff.player.domain.command.ProfileCustomizationCommand;
import com.joutio.bff.player.domain.model.AvatarStyle;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.AvatarOptions;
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
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Compose la personnalisation d'un profil pour une commande : récompenses et titres débloqués lus par le bus de requêtes
 * de progression, en parallèle (une progression absente ne débloque rien), Premium du joueur connecté, et style lu dans
 * les options JSON d'un avatar (Jackson).
 */
@Component
@SecondaryAdapter
public class ProfileCustomizationAdapter implements ProfileCustomizationPort {

    private final QueryGateway queryGateway;
    private final ObjectMapper objectMapper;

    public ProfileCustomizationAdapter(QueryGateway queryGateway, ObjectMapper objectMapper) {
        this.queryGateway = queryGateway;
        this.objectMapper = objectMapper;
    }

    @Override
    public CompletableFuture<ProfileCustomization> customization(ProfileCustomizationCommand command) {
        PlayerIdentifier playerId = command.playerId();
        com.joutio.progression.domain.identifier.PlayerIdentifier progressionPlayer =
                new com.joutio.progression.domain.identifier.PlayerIdentifier(playerId.value());
        CompletableFuture<@Nullable PlayerRewards> rewards = queryGateway.query(
                new RewardQuery.GetRewardsQuery(progressionPlayer),
                QueryResponseTypes.instanceOf(PlayerRewards.class));
        CompletableFuture<@Nullable PlayerUnlocks> unlocks = queryGateway.query(
                new ProgressionQuery.GetUnlocksQuery(progressionPlayer),
                QueryResponseTypes.instanceOf(PlayerUnlocks.class));
        Optional<AvatarStyle> avatarStyle = switch (command) {
            case UpdateAvatarCommand update -> Optional.ofNullable(update.avatarOptions()).flatMap(this::styleOf);
            case EquipTitleCommand _ -> Optional.empty();
        };
        return rewards.thenCombine(unlocks, (rewarded, unlocked) -> ProfileCustomization.restore(
                playerId,
                command.player().premium(),
                micahRewarded(rewarded),
                titlesOf(unlocked),
                avatarStyle));
    }

    /**
     * Le style nommé dans les options JSON ({@link AvatarStyle#MICAH} sans style nommé) ; vide si les options ne sont
     * pas un objet JSON ou nomment un style inconnu.
     */
    private Optional<AvatarStyle> styleOf(AvatarOptions options) {
        JsonNode node;
        try {
            node = objectMapper.readTree(options.value());
        } catch (JsonProcessingException unreadable) {
            return Optional.empty();
        }
        if (node == null || !node.isObject()) {
            return Optional.empty();
        }
        return AvatarStyle.of(node.path("style").asText(AvatarStyle.MICAH.key()));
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
