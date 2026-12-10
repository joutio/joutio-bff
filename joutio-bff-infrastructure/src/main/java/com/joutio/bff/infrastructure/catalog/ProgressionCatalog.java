package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.problem.BffError;
import com.joutio.bff.application.query.Access;
import com.joutio.bff.application.query.PairKey;
import com.joutio.bff.application.query.Query;
import com.joutio.bff.application.query.Read;
import com.joutio.progression.domain.identifier.GameIdentifier;
import com.joutio.progression.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.identifier.TopicIdentifier;
import com.joutio.progression.domain.query.Activity;
import com.joutio.progression.domain.query.ActivityQuery;
import com.joutio.progression.domain.query.BadgeCollection;
import com.joutio.progression.domain.query.BadgeProgress;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.progression.domain.query.GameReward;
import com.joutio.progression.domain.query.GameXp;
import com.joutio.progression.domain.query.PlayerRewards;
import com.joutio.progression.domain.query.PlayerTitles;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.progression.domain.query.RewardQuery;
import com.joutio.progression.domain.query.TopicProgress;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

/** Progression : Elo et bilan des duels, badges, récompenses, maîtrise par sujet, ce qu'une partie a rapporté. */
@Configuration(proxyBeanMethods = false)
public class ProgressionCatalog {

    /** Elo, meilleur Elo et bilan des duels humains ; Elo de départ à la version -1 avant tout duel. */
    @Bean
    Query<DuelProgress> duelProgress() {
        return Query.of("duel-progress",
                        key -> new ProgressionQuery.GetDuelProgressQuery(new PlayerIdentifier(key)),
                        DuelProgress.class,
                        DuelProgress::version)
                .access(Access.AUTHENTICATED);
    }

    /** Compteurs des badges et badges acquis ; vides à la version -1. */
    @Bean
    Query<BadgeProgress> badgeProgress() {
        return Query.of("badge-progress",
                        key -> new ProgressionQuery.GetBadgeProgressQuery(new PlayerIdentifier(key)),
                        BadgeProgress.class,
                        BadgeProgress::version)
                .access(Access.AUTHENTICATED);
    }

    /** Récompenses débloquées, chacune avec le badge qui l'a ouverte ; le catalogue est dans le client. */
    @Bean
    Query<PlayerRewards> rewards() {
        return Query.of("rewards",
                        key -> new RewardQuery.GetRewardsQuery(new PlayerIdentifier(key)),
                        PlayerRewards.class,
                        PlayerRewards::version)
                .access(Access.SELF);
    }

    /** Progression d'un joueur dans un sujet, clé {@code joueur:sujet} ; 0 XP à la version -1. */
    @Bean
    Query<TopicProgress> topicProgress() {
        return Query.of("topic-progress",
                        key -> {
                            PairKey pair = PairKey.parse(key);
                            return new ProgressionQuery.GetTopicProgressQuery(
                                    new PlayerIdentifier(pair.first()),
                                    new TopicIdentifier(pair.second()));
                        },
                        TopicProgress.class,
                        TopicProgress::version)
                .access(Access.AUTHENTICATED);
    }

    /**
     * Ce qu'une partie a rapporté à un joueur, clé {@code joueur:partie}, {@code null} tant que rien n'est compté ;
     * lue aussi pour l'adversaire.
     */
    @Bean
    Query<GameReward> gameReward() {
        return Query.of("game-reward",
                        key -> {
                            PairKey pair = PairKey.parse(key);
                            return new ProgressionQuery.GetGameRewardQuery(
                                    new PlayerIdentifier(pair.first()),
                                    new GameIdentifier(pair.second()));
                        },
                        GameReward.class,
                        GameReward::version)
                .access(Access.AUTHENTICATED);
    }

    /** Un joueur, désigné par la lecture. */
    public record PlayerParams(@NotBlank String userId) {
    }

    /** Fenêtre d'activité : les 365 derniers jours par défaut. */
    public record ActivityParams(@NotBlank String userId,
                                 @Nullable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                 @Nullable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    }

    /** Les parties dont on veut l'XP gagnée, 100 au plus. */
    public record GamesXpParams(@NotBlank String userId, @NotEmpty @Size(max = 100) List<String> ids) {
    }

    /** Collection de badges : tout le catalogue, avec la progression de chaque compteur. */
    @Bean
    Read<PlayerParams> playerBadges() {
        return Read.one("player-badges", PlayerParams.class, BadgeCollection.class)
                .query((_, params) -> new ProgressionQuery.GetBadgeCollectionQuery(new PlayerIdentifier(params.userId())));
    }

    /** Activité journalière et séries ; la série courante est recalculée à la date de la requête. */
    @Bean
    Read<ActivityParams> playerActivity() {
        return Read.one("player-activity", ActivityParams.class, Activity.class)
                .query((_, params) -> {
                    LocalDate to = Objects.requireNonNullElseGet(params.to(), LocalDate::now);
                    LocalDate from = Objects.requireNonNullElseGet(params.from(), () -> to.minusDays(364));
                    if (from.isAfter(to) || ChronoUnit.DAYS.between(from, to) > 366) {
                        throw BffError.INVALID_ACTIVITY_RANGE.problem();
                    }
                    return new ActivityQuery.GetActivityQuery(new PlayerIdentifier(params.userId()), from, to);
                });
    }

    /** Titres débloqués et titre porté ; le client compose le libellé. */
    @Bean
    Read<PlayerParams> playerTitles() {
        return Read.one("player-titles", PlayerParams.class, PlayerTitles.class)
                .query((_, params) -> new ProgressionQuery.GetTitlesQuery(new PlayerIdentifier(params.userId())));
    }

    /** Parties et XP par sujet (« Sujets joués »). */
    @Bean
    Read<PlayerParams> playedTopics() {
        return Read.list("played-topics", PlayerParams.class, TopicProgress.class)
                .query((_, params) -> new ProgressionQuery.GetTopicProgressionsQuery(new PlayerIdentifier(params.userId())));
    }

    /** XP et variation d'Elo gagnées par le joueur sur ces parties (lignes de l'historique). */
    @Bean
    Read<GamesXpParams> playerGamesXp() {
        return Read.list("player-games-xp", GamesXpParams.class, GameXp.class)
                .query((_, params) -> new ProgressionQuery.GetGamesXpQuery(
                        new PlayerIdentifier(params.userId()),
                        params.ids().stream().map(GameIdentifier::new).toList()));
    }
}
