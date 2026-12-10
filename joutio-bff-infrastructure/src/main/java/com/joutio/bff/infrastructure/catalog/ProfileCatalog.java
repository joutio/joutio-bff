package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.ProfileEdits;
import com.joutio.bff.application.UserBlockService;
import com.joutio.bff.application.command.Command;
import com.joutio.bff.application.query.Access;
import com.joutio.bff.application.query.PairKey;
import com.joutio.bff.application.query.Query;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.command.PlayerBlockCommand.BlockPlayerCommand;
import com.joutio.player.domain.command.PlayerBlockCommand.UnblockPlayerCommand;
import com.joutio.player.domain.command.PlayerFollowCommand.FollowPlayerCommand;
import com.joutio.player.domain.command.PlayerFollowCommand.UnfollowPlayerCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerBannerCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerBioCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerCountryCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerPseudonymCommand;
import com.joutio.player.domain.command.PlayerSettingsCommand.CompleteOnboardingCommand;
import com.joutio.player.domain.command.PlayerSettingsCommand.UpdatePlayerAutoTrainCommand;
import com.joutio.player.domain.command.PlayerSettingsCommand.UpdatePlayerInterestsCommand;
import com.joutio.player.domain.command.PlayerSettingsCommand.UpdatePlayerLanguageCommand;
import com.joutio.player.domain.event.PlayerBlockEvent;
import com.joutio.player.domain.event.PlayerFollowEvent;
import com.joutio.player.domain.event.PlayerPresenceEvent;
import com.joutio.player.domain.event.PlayerProfileEvent;
import com.joutio.player.domain.event.PlayerSettingsEvent;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.BannerUrl;
import com.joutio.player.domain.model.CountryCode;
import com.joutio.player.domain.model.InterestCode;
import com.joutio.player.domain.model.PlayerBio;
import com.joutio.player.domain.model.PlayerInterests;
import com.joutio.player.domain.model.Pseudonym;
import com.joutio.player.domain.query.PlayerBlock;
import com.joutio.player.domain.query.PlayerFollow;
import com.joutio.player.domain.query.PlayerPopularity;
import com.joutio.player.domain.query.PlayerPopularityEvent;
import com.joutio.player.domain.query.PlayerPresence;
import com.joutio.player.domain.query.PlayerPresenceQuery;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.player.domain.query.RelationQuery;
import com.joutio.theme.domain.model.TopicCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;
import java.util.List;

/**
 * Joueur (player) : profil public, réglages privés, présence, relations ; une commande par champ du joueur connecté.
 */
@Configuration(proxyBeanMethods = false)
public class ProfileCatalog {

    public record PseudonymRequest(@NotBlank String pseudonym) {
    }

    /** {@code avatarOptions} absent ou vide : l'avatar par défaut. */
    public record AvatarRequest(@Nullable String avatarOptions) {
    }

    /** {@code bio} absente ou vide : efface la bio. */
    public record BioRequest(@Nullable String bio) {
    }

    /** {@code country} absent : efface le pays. Code ISO 3166-1 alpha-2. */
    public record CountryRequest(@Nullable String country) {
    }

    /** {@code bannerUrl} absente : efface la bannière. */
    public record BannerRequest(@Nullable String bannerUrl) {
    }

    /** {@code titleKey} ({@code sujet:PALIER}) absente : ôte le titre porté. */
    public record EquippedTitleRequest(@Nullable String titleKey) {
    }

    public record LanguageRequest(@NotNull Language language) {
    }

    /** Univers ordonnés, le premier est le principal ; trois au plus, sans doublon (player). */
    public record InterestsRequest(@NotNull List<TopicCategory> interests) {
    }

    public record AutoTrainRequest(boolean autoTrainOnTimeout) {
    }

    /** Corps des commandes de relation : le joueur visé. */
    public record PlayerRequest(@NotBlank String userId) {
    }

    @Bean
    Query<PlayerProfile, PlayerProfileEvent> profile() {
        return Query.events("profile",
                        key -> new ProfileQuery.GetProfileQuery(new PlayerIdentifier(key)),
                        PlayerProfile.class,
                        PlayerProfile::version,
                        PlayerProfileEvent.class)
                .access(Access.AUTHENTICATED);
    }

    /** Réglages du joueur ; avant tout réglage, les valeurs par défaut à la version -1. */
    @Bean
    Query<PlayerSettings, PlayerSettingsEvent> profileSettings() {
        return Query.events("profile-settings",
                        key -> new ProfileQuery.GetProfileSettingsQuery(new PlayerIdentifier(key)),
                        PlayerSettings.class,
                        PlayerSettings::version,
                        PlayerSettingsEvent.class)
                .access(Access.SELF);
    }

    /** Statut du joueur (en ligne, en partie, hors ligne), puis chacun de ses changements. */
    @Bean
    Query<PlayerPresence, PlayerPresenceEvent> presence() {
        return Query.events("presence",
                        key -> new PlayerPresenceQuery.GetPresenceQuery(new PlayerIdentifier(key)),
                        PlayerPresence.class,
                        PlayerPresence::version,
                        PlayerPresenceEvent.class)
                .access(Access.AUTHENTICATED);
    }

    /** Abonnés et abonnements d'un joueur, recomptés à chaque suivi. */
    @Bean
    Query<PlayerPopularity, PlayerPopularityEvent> playerPopularity() {
        return Query.events("player-popularity",
                        key -> new RelationQuery.GetPlayerPopularityQuery(new PlayerIdentifier(key)),
                        PlayerPopularity.class,
                        PlayerPopularity::version,
                        PlayerPopularityEvent.class)
                .access(Access.AUTHENTICATED);
    }

    /** Le suivi d'un joueur par le lecteur, clé {@code lecteur:suivi}. */
    @Bean
    Query<PlayerFollow, PlayerFollowEvent> playerFollow() {
        return Query.events("player-follow",
                        key -> {
                            PairKey pair = PairKey.parse(key);
                            return new RelationQuery.GetPlayerFollowQuery(
                                    new PlayerIdentifier(pair.first()),
                                    new PlayerIdentifier(pair.second()));
                        },
                        PlayerFollow.class,
                        PlayerFollow::version,
                        PlayerFollowEvent.class)
                .access(Access.VIEWER);
    }

    /**
     * Un blocage, clé {@code bloqueur:bloqué}, lu par l'une et l'autre partie : le blocage est symétrique (défis,
     * abonnements, appariement).
     */
    @Bean
    Query<PlayerBlock, PlayerBlockEvent> playerBlock() {
        return Query.events("player-block",
                        key -> {
                            PairKey pair = PairKey.parse(key);
                            return new RelationQuery.GetPlayerBlockQuery(
                                    new PlayerIdentifier(pair.first()),
                                    new PlayerIdentifier(pair.second()));
                        },
                        PlayerBlock.class,
                        PlayerBlock::version,
                        PlayerBlockEvent.class)
                .access(Access.PARTY);
    }

    /** Pseudonyme unique, vérifié par player. */
    @Bean
    Command<PseudonymRequest> updatePseudonym() {
        return Command.of("update-pseudonym", PseudonymRequest.class, (user, body) -> {
            PlayerIdentifier playerId = new PlayerIdentifier(user);
            return UpdatePlayerPseudonymCommand.of(playerId, playerId, new Pseudonym(body.pseudonym()), Instant.now());
        });
    }

    /** Un style réservé exige le Premium ou la récompense ({@link ProfileEdits}). */
    @Bean
    Command<AvatarRequest> updateAvatar(ProfileEdits edits) {
        return Command.prepared("update-avatar", AvatarRequest.class,
                (user, body) -> edits.avatar(user, body.avatarOptions()));
    }

    @Bean
    Command<BioRequest> updateBio() {
        return Command.of("update-bio", BioRequest.class, (user, body) -> {
            PlayerIdentifier playerId = new PlayerIdentifier(user);
            PlayerBio bio = null;
            if (body.bio() != null && !body.bio().isBlank()) {
                bio = new PlayerBio(body.bio());
            }
            return UpdatePlayerBioCommand.of(playerId, playerId, bio, Instant.now());
        });
    }

    @Bean
    Command<CountryRequest> updateCountry() {
        return Command.of("update-country", CountryRequest.class, (user, body) -> {
            PlayerIdentifier playerId = new PlayerIdentifier(user);
            CountryCode country = null;
            if (body.country() != null && !body.country().isBlank()) {
                country = new CountryCode(body.country());
            }
            return UpdatePlayerCountryCommand.of(playerId, playerId, country, Instant.now());
        });
    }

    @Bean
    Command<BannerRequest> updateBanner() {
        return Command.of("update-banner", BannerRequest.class, (user, body) -> {
            PlayerIdentifier playerId = new PlayerIdentifier(user);
            BannerUrl banner = null;
            if (body.bannerUrl() != null && !body.bannerUrl().isBlank()) {
                banner = new BannerUrl(body.bannerUrl());
            }
            return UpdatePlayerBannerCommand.of(playerId, playerId, banner, Instant.now());
        });
    }

    /** Le titre doit être débloqué (progression, {@link ProfileEdits}). */
    @Bean
    Command<EquippedTitleRequest> updateEquippedTitle(ProfileEdits edits) {
        return Command.prepared("update-equipped-title", EquippedTitleRequest.class,
                (user, body) -> edits.equippedTitle(user, body.titleKey()));
    }

    @Bean
    Command<LanguageRequest> updateLanguage() {
        return Command.of("update-language", LanguageRequest.class, (user, body) -> {
            PlayerIdentifier playerId = new PlayerIdentifier(user);
            return UpdatePlayerLanguageCommand.of(playerId, playerId, body.language(), Instant.now());
        });
    }

    @Bean
    Command<InterestsRequest> updateInterests() {
        return Command.of("update-interests", InterestsRequest.class, (user, body) -> {
            PlayerIdentifier playerId = new PlayerIdentifier(user);
            List<InterestCode> codes = body.interests()
                    .stream()
                    .map(category -> new InterestCode(category.name()))
                    .toList();
            return UpdatePlayerInterestsCommand.of(playerId, playerId, new PlayerInterests(codes), Instant.now());
        });
    }

    @Bean
    Command<AutoTrainRequest> updateAutoTrain() {
        return Command.of("update-auto-train", AutoTrainRequest.class, (user, body) -> {
            PlayerIdentifier playerId = new PlayerIdentifier(user);
            return UpdatePlayerAutoTrainCommand.of(playerId, playerId, body.autoTrainOnTimeout(), Instant.now());
        });
    }

    /** Fin explicite ou passage de l'onboarding ; idempotente. */
    @Bean
    Command<Void> completeOnboarding() {
        return Command.of("complete-onboarding",
                user -> CompleteOnboardingCommand.of(new PlayerIdentifier(user), Instant.now()));
    }

    /** Refusé entre deux joueurs en relation de blocage. */
    @Bean
    Command<PlayerRequest> followPlayer(UserBlockService blocks) {
        return Command.prepared("follow-player", PlayerRequest.class, (user, body) ->
                blocks.requireNotBlocked(user, body.userId())
                        .thenApply(_ -> FollowPlayerCommand.of(
                                new PlayerIdentifier(user),
                                new PlayerIdentifier(body.userId()),
                                Instant.now())));
    }

    @Bean
    Command<PlayerRequest> unfollowPlayer() {
        return Command.of("unfollow-player", PlayerRequest.class,
                (user, body) -> UnfollowPlayerCommand.of(
                        new PlayerIdentifier(user),
                        new PlayerIdentifier(body.userId()),
                        Instant.now()));
    }

    /** Effet symétrique (défis, abonnements, salons, appariement) ; les abonnements sont retirés. */
    @Bean
    Command<PlayerRequest> blockPlayer() {
        return Command.of("block-player", PlayerRequest.class,
                (user, body) -> BlockPlayerCommand.of(
                        new PlayerIdentifier(user),
                        new PlayerIdentifier(body.userId()),
                        Instant.now()));
    }

    @Bean
    Command<PlayerRequest> unblockPlayer() {
        return Command.of("unblock-player", PlayerRequest.class,
                (user, body) -> UnblockPlayerCommand.of(
                        new PlayerIdentifier(user),
                        new PlayerIdentifier(body.userId()),
                        Instant.now()));
    }
}
