package com.joutio.bff.catalog.infrastructure.in.declaration.player;

import com.joutio.bff.catalog.domain.declaration.Access;
import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import com.joutio.bff.catalog.domain.model.FollowDirection;
import com.joutio.bff.catalog.domain.model.PairKey;
import com.joutio.bff.catalog.infrastructure.in.declaration.player.request.BlockPlayerRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.player.request.CheckPseudonymAvailabilityRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.player.request.EquipTitleRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.player.request.FollowPlayerRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.player.request.GetFollowsRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.player.request.UnblockPlayerRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.player.request.UnfollowPlayerRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.player.request.UpdateAvatarRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.player.request.UpdatePlayerAutoTrainRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.player.request.UpdatePlayerBannerRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.player.request.UpdatePlayerBioRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.player.request.UpdatePlayerCountryRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.player.request.UpdatePlayerInterestsRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.player.request.UpdatePlayerLanguageRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.player.request.UpdatePlayerPseudonymRequest;
import com.joutio.bff.player.application.port.in.CheckPlayerBlockUseCase;
import com.joutio.bff.player.application.port.in.EquipTitleUseCase;
import com.joutio.bff.player.application.port.in.UpdateAvatarUseCase;
import com.joutio.bff.player.domain.model.CheckPlayerBlockQuery;
import com.joutio.player.domain.command.PlayerFollowCommand.FollowPlayerCommand;
import com.joutio.player.domain.command.PlayerSettingsCommand.CompleteOnboardingCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerBlock;
import com.joutio.player.domain.query.PlayerFollow;
import com.joutio.player.domain.query.PlayerPopularity;
import com.joutio.player.domain.query.PlayerPresence;
import com.joutio.player.domain.query.PlayerPresenceQuery;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.player.domain.query.PseudonymAvailability;
import com.joutio.player.domain.query.RelationQuery;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Instant;

/**
 * Joueur (player) : profil public, réglages privés, présence, relations ; une commande par champ du joueur connecté.
 */
@Configuration(proxyBeanMethods = false)
@PrimaryAdapter
public class ProfileCatalog {

    @Bean
    SubscribableQueryDeclaration<PlayerProfile> profile() {
        return SubscribableQueryDeclaration.of("profile",
                        key -> new ProfileQuery.GetProfileQuery(new PlayerIdentifier(key)),
                        PlayerProfile.class)
                .access(Access.AUTHENTICATED);
    }

    /** Réglages du joueur ; avant tout réglage, les valeurs par défaut à la version -1. */
    @Bean
    SubscribableQueryDeclaration<PlayerSettings> profileSettings() {
        return SubscribableQueryDeclaration.of("profile-settings",
                        key -> new ProfileQuery.GetProfileSettingsQuery(new PlayerIdentifier(key)),
                        PlayerSettings.class)
                .access(Access.SELF);
    }

    /** Statut du joueur (en ligne, en partie, hors ligne). */
    @Bean
    SubscribableQueryDeclaration<PlayerPresence> presence() {
        return SubscribableQueryDeclaration.of("presence",
                        key -> new PlayerPresenceQuery.GetPresenceQuery(new PlayerIdentifier(key)),
                        PlayerPresence.class)
                .access(Access.AUTHENTICATED);
    }

    /** Abonnés et abonnements d'un joueur, recomptés à chaque suivi. */
    @Bean
    SubscribableQueryDeclaration<PlayerPopularity> playerPopularity() {
        return SubscribableQueryDeclaration.of("player-popularity",
                        key -> new RelationQuery.GetPlayerPopularityQuery(new PlayerIdentifier(key)),
                        PlayerPopularity.class)
                .access(Access.AUTHENTICATED);
    }

    /** Le suivi d'un joueur par le lecteur, clé {@code lecteur:suivi}. */
    @Bean
    SubscribableQueryDeclaration<PlayerFollow> playerFollow() {
        return SubscribableQueryDeclaration.of("player-follow",
                        key -> {
                            PairKey pair = PairKey.parse(key);
                            return new RelationQuery.GetPlayerFollowQuery(
                                    new PlayerIdentifier(pair.first()),
                                    new PlayerIdentifier(pair.second()));
                        },
                        PlayerFollow.class)
                .access(Access.VIEWER);
    }

    /**
     * Un blocage, clé {@code bloqueur:bloqué}, lu par l'une et l'autre partie : le blocage est symétrique (défis,
     * abonnements, appariement).
     */
    @Bean
    SubscribableQueryDeclaration<PlayerBlock> playerBlock() {
        return SubscribableQueryDeclaration.of("player-block",
                        key -> {
                            PairKey pair = PairKey.parse(key);
                            return new RelationQuery.GetPlayerBlockQuery(
                                    new PlayerIdentifier(pair.first()),
                                    new PlayerIdentifier(pair.second()));
                        },
                        PlayerBlock.class)
                .access(Access.PARTY);
    }

    /** Pseudonyme unique, vérifié par player. */
    @Bean
    CommandDeclaration<UpdatePlayerPseudonymRequest> updatePseudonym() {
        return CommandDeclaration.of("update-pseudonym", UpdatePlayerPseudonymRequest.class, (session, body) -> body.toCommand(session));
    }

    /** Un style réservé exige le Premium ou la récompense ({@link UpdateAvatarUseCase}). */
    @Bean
    CommandDeclaration<UpdateAvatarRequest> updateAvatar(UpdateAvatarUseCase avatars, Clock clock) {
        return CommandDeclaration.prepared("update-avatar",
                UpdateAvatarRequest.class,
                (session, body) -> avatars.update(body.toCommand(session, clock.instant())));
    }

    @Bean
    CommandDeclaration<UpdatePlayerBioRequest> updateBio() {
        return CommandDeclaration.of("update-bio", UpdatePlayerBioRequest.class, (session, body) -> body.toCommand(session));
    }

    @Bean
    CommandDeclaration<UpdatePlayerCountryRequest> updateCountry() {
        return CommandDeclaration.of("update-country", UpdatePlayerCountryRequest.class, (session, body) -> body.toCommand(session));
    }

    @Bean
    CommandDeclaration<UpdatePlayerBannerRequest> updateBanner() {
        return CommandDeclaration.of("update-banner", UpdatePlayerBannerRequest.class, (session, body) -> body.toCommand(session));
    }

    /** Le titre doit être débloqué (progression, {@link EquipTitleUseCase}). */
    @Bean
    CommandDeclaration<EquipTitleRequest> updateEquippedTitle(EquipTitleUseCase titles, Clock clock) {
        return CommandDeclaration.prepared("update-equipped-title",
                EquipTitleRequest.class,
                (session, body) -> titles.equip(body.toCommand(session, clock.instant())));
    }

    @Bean
    CommandDeclaration<UpdatePlayerLanguageRequest> updateLanguage() {
        return CommandDeclaration.of("update-language", UpdatePlayerLanguageRequest.class, (session, body) -> body.toCommand(session));
    }

    @Bean
    CommandDeclaration<UpdatePlayerInterestsRequest> updateInterests() {
        return CommandDeclaration.of("update-interests", UpdatePlayerInterestsRequest.class, (session, body) -> body.toCommand(session));
    }

    @Bean
    CommandDeclaration<UpdatePlayerAutoTrainRequest> updateAutoTrain() {
        return CommandDeclaration.of("update-auto-train", UpdatePlayerAutoTrainRequest.class, (session, body) -> body.toCommand(session));
    }

    /** Fin explicite ou passage de l'onboarding ; idempotente. */
    @Bean
    CommandDeclaration<Void> completeOnboarding() {
        return CommandDeclaration.of("complete-onboarding",
                session -> CompleteOnboardingCommand.of(session.playerId(), Instant.now()));
    }

    /** Refusé entre deux joueurs en relation de blocage. */
    @Bean
    CommandDeclaration<FollowPlayerRequest> followPlayer(CheckPlayerBlockUseCase blocks) {
        return CommandDeclaration.prepared("follow-player", FollowPlayerRequest.class, (session, body) -> {
            FollowPlayerCommand command = body.toCommand(session);
            return blocks.requireNotBlocked(new CheckPlayerBlockQuery(command.followerId(), command.followedId()))
                    .thenApply(_ -> command);
        });
    }

    @Bean
    CommandDeclaration<UnfollowPlayerRequest> unfollowPlayer() {
        return CommandDeclaration.of("unfollow-player", UnfollowPlayerRequest.class,
                (session, body) -> body.toCommand(session));
    }

    /** Effet symétrique (défis, abonnements, salons, appariement) ; les abonnements sont retirés. */
    @Bean
    CommandDeclaration<BlockPlayerRequest> blockPlayer() {
        return CommandDeclaration.of("block-player", BlockPlayerRequest.class,
                (session, body) -> body.toCommand(session));
    }

    @Bean
    CommandDeclaration<UnblockPlayerRequest> unblockPlayer() {
        return CommandDeclaration.of("unblock-player", UnblockPlayerRequest.class,
                (session, body) -> body.toCommand(session));
    }

    /** Pseudonyme en saisie ; le pseudonyme actuel du joueur est « disponible ». */
    @Bean
    QueryDeclaration<CheckPseudonymAvailabilityRequest> pseudonymAvailability() {
        return QueryDeclaration.one("pseudonym-availability", CheckPseudonymAvailabilityRequest.class, PseudonymAvailability.class)
                .query((session, params) -> params.toQuery(session));
    }

    /** Suivis en cours du joueur, les plus récents d'abord. */
    @Bean
    QueryDeclaration<GetFollowsRequest> following() {
        return QueryDeclaration.page("following", GetFollowsRequest.class, PlayerFollow.class)
                .query((_, params) -> params.toQuery(FollowDirection.FOLLOWING));
    }

    /** Abonnés en cours, les plus récents d'abord. */
    @Bean
    QueryDeclaration<GetFollowsRequest> followers() {
        return QueryDeclaration.page("followers", GetFollowsRequest.class, PlayerFollow.class)
                .query((_, params) -> params.toQuery(FollowDirection.FOLLOWERS));
    }

    /** Joueurs bloqués par le joueur connecté, les plus récents d'abord. */
    @Bean
    QueryDeclaration<QueryDeclaration.NoParams> blockedPlayers() {
        return QueryDeclaration.list("blocked-players", QueryDeclaration.NoParams.class, PlayerBlock.class)
                .query((session, _) -> new RelationQuery.GetBlockedPlayersQuery(session.playerId()));
    }
}
