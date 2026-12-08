package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.ProfileEdits;
import com.joutio.bff.application.UserBlockService;
import com.joutio.bff.application.command.Command;
import com.joutio.bff.application.query.Access;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.command.PlayerBlockCommand;
import com.joutio.player.domain.command.PlayerFollowCommand;
import com.joutio.player.domain.command.PlayerSettingsCommand.CompleteOnboardingCommand;
import com.joutio.player.domain.model.PlayerProfilePatch;
import com.joutio.player.domain.model.PlayerSettingsPatch;
import com.joutio.theme.domain.model.TopicCategory;
import jakarta.validation.constraints.NotBlank;
import org.jspecify.annotations.Nullable;
import com.joutio.bff.application.query.Query;
import com.joutio.progression.domain.event.BadgeProgressEvent;
import com.joutio.progression.domain.event.DuelProgressEvent;
import com.joutio.progression.domain.event.GameRewardEvent;
import com.joutio.progression.domain.event.RewardProgressEvent;
import com.joutio.progression.domain.event.TopicProgressEvent;
import com.joutio.progression.domain.model.BadgeProgress;
import com.joutio.progression.domain.model.DuelProgress;
import com.joutio.progression.domain.model.GameReward;
import com.joutio.progression.domain.model.PlayerRewards;
import com.joutio.progression.domain.model.TopicProgress;
import com.joutio.player.domain.event.PlayerBlockEvent;
import com.joutio.player.domain.event.PlayerFollowEvent;
import com.joutio.player.domain.event.PlayerPopularityEvent;
import com.joutio.player.domain.event.PlayerProfileEvent;
import com.joutio.player.domain.event.PlayerSettingsEvent;
import com.joutio.player.domain.model.PlayerBlock;
import com.joutio.player.domain.model.PlayerFollow;
import com.joutio.player.domain.model.PlayerPopularity;
import com.joutio.player.domain.model.PlayerPresence;
import com.joutio.player.domain.model.PlayerProfile;
import com.joutio.player.domain.model.PlayerSettings;
import com.joutio.player.domain.query.PresenceQuery;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.player.domain.query.RelationQuery;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.progression.domain.query.RewardQuery;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;
import java.util.List;

/**
 * Joueur (player : profil public, réglages privés, présence, relations) et progression (duels, badges, sujets,
 * récompenses, récompense d'une partie) ; les commandes du joueur connecté sur son profil, ses réglages et ses relations.
 */
@Configuration(proxyBeanMethods = false)
public class ProfileCatalog {

    /** Corps de {@code edit-settings} : {@code null} laisse un réglage inchangé. */
    public record EditSettingsRequest(@Nullable Language language,
                                      @Nullable List<TopicCategory> interests,
                                      @Nullable Boolean autoTrainOnTimeout) {
    }

    /** Corps des commandes de relation : le joueur visé. */
    public record PlayerRequest(@NotBlank String userId) {
    }

    @Bean
    Query<PlayerProfile, PlayerProfileEvent> profile() {
        return Query.events("profile", ProfileQuery.GetProfileQuery::new, PlayerProfile.class, PlayerProfile::version,
                        PlayerProfileEvent.class)
                .access(Access.AUTHENTICATED);
    }

    /** Réglages du joueur ; avant tout réglage, les valeurs par défaut à la version -1. */
    @Bean
    Query<PlayerSettings, PlayerSettingsEvent> profileSettings() {
        return Query.events("profile-settings", ProfileQuery.GetProfileSettingsQuery::new, PlayerSettings.class,
                        PlayerSettings::version, PlayerSettingsEvent.class)
                .access(Access.SELF);
    }

    /** Elo et bilan des duels humains ; Elo de départ à la version -1 avant tout duel. */
    @Bean
    Query<DuelProgress, DuelProgressEvent> duelProgress() {
        return Query.events("duel-progress", ProgressionQuery.GetDuelProgressQuery::new, DuelProgress.class,
                        DuelProgress::version, DuelProgressEvent.class)
                .access(Access.AUTHENTICATED);
    }

    /** Compteurs des badges et badges acquis ; vides à la version -1. */
    @Bean
    Query<BadgeProgress, BadgeProgressEvent> badgeProgress() {
        return Query.events("badge-progress", ProgressionQuery.GetBadgeProgressQuery::new, BadgeProgress.class,
                        BadgeProgress::version, BadgeProgressEvent.class)
                .access(Access.AUTHENTICATED);
    }

    /** Récompenses débloquées ; le catalogue est dans le client. */
    @Bean
    Query<PlayerRewards, RewardProgressEvent> rewards() {
        return Query.events("rewards", RewardQuery.GetRewardsQuery::new, PlayerRewards.class, PlayerRewards::version,
                        RewardProgressEvent.class)
                .access(Access.SELF);
    }

    /** Progression d'un joueur dans un sujet, clé {@code joueur:sujet} ; 0 XP à la version -1. */
    @Bean
    Query<TopicProgress, TopicProgressEvent> topicProgress() {
        return Query.events("topic-progress", ProgressionQuery.GetTopicProgressQuery::new, TopicProgress.class,
                        TopicProgress::version, TopicProgressEvent.class)
                .access(Access.AUTHENTICATED);
    }

    /**
     * Ce qu'une partie a rapporté à un joueur, clé {@code joueur:partie}, {@code null} tant que rien n'est compté ;
     * lue aussi pour l'adversaire.
     */
    @Bean
    Query<GameReward, GameRewardEvent> gameReward() {
        return Query.events("game-reward", ProgressionQuery.GetGameRewardQuery::new, GameReward.class,
                        GameReward::version, GameRewardEvent.class)
                .access(Access.AUTHENTICATED);
    }

    /** Présence, hors event store : servie entière à chaque changement de statut. */
    @Bean
    Query<PlayerPresence, PlayerPresence> presence() {
        return Query.of("presence", PresenceQuery.GetPresenceQuery::new, PlayerPresence.class, PlayerPresence::version)
                .access(Access.AUTHENTICATED);
    }

    /** Abonnés et abonnements d'un joueur. */
    @Bean
    Query<PlayerPopularity, PlayerPopularityEvent> playerPopularity() {
        return Query.events("player-popularity", RelationQuery.GetPlayerPopularityQuery::new, PlayerPopularity.class,
                        PlayerPopularity::version, PlayerPopularityEvent.class)
                .access(Access.AUTHENTICATED);
    }

    /** Le suivi d'un joueur par le lecteur, clé {@code lecteur:suivi}. */
    @Bean
    Query<PlayerFollow, PlayerFollowEvent> playerFollow() {
        return Query.events("player-follow", RelationQuery.GetPlayerFollowQuery::new, PlayerFollow.class,
                        PlayerFollow::version, PlayerFollowEvent.class)
                .access(Access.VIEWER);
    }

    /**
     * Un blocage, clé {@code bloqueur:bloqué}, lu par l'une et l'autre partie : le blocage est symétrique (défis,
     * abonnements, appariement).
     */
    @Bean
    Query<PlayerBlock, PlayerBlockEvent> playerBlock() {
        return Query.events("player-block", RelationQuery.GetPlayerBlockQuery::new, PlayerBlock.class,
                        PlayerBlock::version, PlayerBlockEvent.class)
                .access(Access.PARTY);
    }

    /**
     * Correctif du profil public ({@link PlayerProfilePatch}) : {@code null} laisse un champ inchangé, une chaîne vide
     * efface un champ facultatif. Avatar et titre porté sont vérifiés par {@link ProfileEdits}.
     */
    @Bean
    Command<PlayerProfilePatch> editProfile(ProfileEdits edits) {
        return Command.prepared("edit-profile", PlayerProfilePatch.class, edits::profile);
    }

    @Bean
    Command<EditSettingsRequest> editSettings() {
        return Command.of("edit-settings", EditSettingsRequest.class, (user, body) -> ProfileEdits.settings(user,
                new PlayerSettingsPatch(body.language(), null, body.autoTrainOnTimeout()), body.interests()));
    }

    /** Fin explicite ou passage de l'onboarding ; idempotente. */
    @Bean
    Command<Void> completeOnboarding() {
        return Command.of("complete-onboarding", user -> CompleteOnboardingCommand.of(user, Instant.now()));
    }

    /** Refusé entre deux joueurs en relation de blocage. */
    @Bean
    Command<PlayerRequest> followPlayer(UserBlockService blocks) {
        return Command.prepared("follow-player", PlayerRequest.class, (user, body) ->
                blocks.requireNotBlocked(user, body.userId())
                        .thenApply(_ -> PlayerFollowCommand.FollowPlayerCommand.of(user, body.userId())));
    }

    @Bean
    Command<PlayerRequest> unfollowPlayer() {
        return Command.of("unfollow-player", PlayerRequest.class,
                (user, body) -> PlayerFollowCommand.UnfollowPlayerCommand.of(user, body.userId()));
    }

    /** Effet symétrique (défis, abonnements, salons, appariement) ; les abonnements sont retirés. */
    @Bean
    Command<PlayerRequest> blockPlayer() {
        return Command.of("block-player", PlayerRequest.class,
                (user, body) -> PlayerBlockCommand.BlockPlayerCommand.of(user, body.userId()));
    }

    @Bean
    Command<PlayerRequest> unblockPlayer() {
        return Command.of("unblock-player", PlayerRequest.class,
                (user, body) -> PlayerBlockCommand.UnblockPlayerCommand.of(user, body.userId()));
    }
}
