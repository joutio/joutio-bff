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
import com.joutio.progression.domain.model.GameRewardResponse;
import com.joutio.player.domain.model.ProfileResponse;
import com.joutio.player.domain.model.ProfileSettingsResponse;
import com.joutio.progression.domain.model.ProgressionResponse;
import com.joutio.progression.domain.model.RewardsResponse;
import com.joutio.player.domain.model.PresenceResponse;
import com.joutio.progression.domain.model.TopicProgressResponse;
import com.joutio.player.domain.query.PresenceQuery;
import com.joutio.player.domain.query.ProfileQuery;
import com.joutio.player.domain.query.RelationQuery;
import com.joutio.player.domain.model.FollowCountsResponse;
import com.joutio.player.domain.model.RelationResponse;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.progression.domain.query.RewardQuery;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;
import java.util.List;

/**
 * Joueur (player : profil public, réglages privés, présence, relations) et progression (progression, récompenses,
 * récompense d'un duel) ; les commandes du joueur connecté sur son profil, ses réglages et ses relations.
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
    Query<ProfileResponse, ProfileResponse> profile() {
        return Query.of("profile", ProfileQuery.GetProfileQuery::new, ProfileResponse.class, ProfileResponse::version)
                .access(Access.AUTHENTICATED);
    }

    @Bean
    Query<ProfileSettingsResponse, ProfileSettingsResponse> profileSettings() {
        return Query.of("profile-settings", ProfileQuery.GetProfileSettingsQuery::new, ProfileSettingsResponse.class,
                        ProfileSettingsResponse::version)
                .access(Access.SELF);
    }

    @Bean
    Query<ProgressionResponse, ProgressionResponse> progression() {
        return Query.of("progression", ProgressionQuery.GetPlayerProgressionQuery::new, ProgressionResponse.class,
                        ProgressionResponse::version)
                .access(Access.AUTHENTICATED);
    }

    @Bean
    Query<RewardsResponse, RewardsResponse> rewards() {
        return Query.of("rewards", RewardQuery.GetRewardsQuery::new, RewardsResponse.class, RewardsResponse::version)
                .access(Access.SELF);
    }

    /** Progression d'un joueur dans un sujet, clé {@code joueur:sujet}. */
    @Bean
    Query<TopicProgressResponse, TopicProgressResponse> topicProgress() {
        return Query.of("topic-progress", ProgressionQuery.GetTopicProgressQuery::new, TopicProgressResponse.class,
                        TopicProgressResponse::version)
                .access(Access.AUTHENTICATED);
    }

    /** Récompense d'un duel, clé {@code lecteur:partie} : profile ne la sert qu'à un joueur récompensé. */
    @Bean
    Query<GameRewardResponse, GameRewardResponse> gameReward() {
        return Query.of("game-reward", ProgressionQuery.GetGameRewardQuery::new, GameRewardResponse.class,
                        GameRewardResponse::version)
                .access(Access.VIEWER);
    }

    @Bean
    Query<PresenceResponse, PresenceResponse> presence() {
        return Query.of("presence", PresenceQuery.GetPresenceQuery::new, PresenceResponse.class,
                        PresenceResponse::version)
                .access(Access.AUTHENTICATED);
    }

    @Bean
    Query<FollowCountsResponse, FollowCountsResponse> followCounts() {
        return Query.of("follow-counts", RelationQuery.GetFollowCountsQuery::new, FollowCountsResponse.class,
                        FollowCountsResponse::version)
                .access(Access.AUTHENTICATED);
    }

    /** La relation du lecteur vers un joueur (clé {@code lecteur:cible}) : abonnement, blocages. */
    @Bean
    Query<RelationResponse, RelationResponse> relation() {
        return Query.of("relation", RelationQuery.GetRelationQuery::new, RelationResponse.class,
                        RelationResponse::version)
                .access(Access.VIEWER);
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
