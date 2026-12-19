package com.joutio.bff.catalog.infrastructure.in.declaration.progression;

import com.joutio.bff.catalog.domain.declaration.Access;
import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import com.joutio.bff.catalog.domain.model.PairKey;
import com.joutio.bff.catalog.infrastructure.in.declaration.progression.request.GetActivityRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.progression.request.GetBadgeCollectionRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.progression.request.GetGamesXpRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.progression.request.GetTitlesRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.progression.request.GetTopicProgressionsRequest;
import com.joutio.progression.domain.identifier.GameIdentifier;
import com.joutio.progression.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.identifier.TopicIdentifier;
import com.joutio.progression.domain.query.Activity;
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
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.LocalDate;

/** Progression : Elo et bilan des duels, badges, récompenses, maîtrise par sujet, ce qu'une partie a rapporté. */
@Configuration(proxyBeanMethods = false)
@PrimaryAdapter
public class ProgressionCatalog {

    /** Elo, meilleur Elo et bilan des duels humains ; Elo de départ à la version -1 avant tout duel. */
    @Bean
    SubscribableQueryDeclaration<DuelProgress> duelProgress() {
        return SubscribableQueryDeclaration.of("duel-progress",
                        key -> new ProgressionQuery.GetDuelProgressQuery(new PlayerIdentifier(key)),
                        DuelProgress.class)
                .access(Access.AUTHENTICATED);
    }

    /** Compteurs des badges et badges acquis ; vides à la version -1. */
    @Bean
    SubscribableQueryDeclaration<BadgeProgress> badgeProgress() {
        return SubscribableQueryDeclaration.of("badge-progress",
                        key -> new ProgressionQuery.GetBadgeProgressQuery(new PlayerIdentifier(key)),
                        BadgeProgress.class)
                .access(Access.AUTHENTICATED);
    }

    /** Récompenses débloquées, chacune avec le badge qui l'a ouverte ; le catalogue est dans le client. */
    @Bean
    SubscribableQueryDeclaration<PlayerRewards> rewards() {
        return SubscribableQueryDeclaration.of("rewards",
                        key -> new RewardQuery.GetRewardsQuery(new PlayerIdentifier(key)),
                        PlayerRewards.class)
                .access(Access.SELF);
    }

    /** Progression d'un joueur dans un sujet, clé {@code joueur:sujet} ; 0 XP à la version -1. */
    @Bean
    SubscribableQueryDeclaration<TopicProgress> topicProgress() {
        return SubscribableQueryDeclaration.of("topic-progress",
                        key -> {
                            PairKey pair = PairKey.parse(key);
                            return new ProgressionQuery.GetTopicProgressQuery(
                                    new PlayerIdentifier(pair.first()),
                                    new TopicIdentifier(pair.second()));
                        },
                        TopicProgress.class)
                .access(Access.AUTHENTICATED);
    }

    /**
     * Ce qu'une partie a rapporté à un joueur, clé {@code joueur:partie}, {@code null} tant que rien n'est compté ;
     * lue aussi pour l'adversaire.
     */
    @Bean
    SubscribableQueryDeclaration<GameReward> gameReward() {
        return SubscribableQueryDeclaration.of("game-reward",
                        key -> {
                            PairKey pair = PairKey.parse(key);
                            return new ProgressionQuery.GetGameRewardQuery(
                                    new PlayerIdentifier(pair.first()),
                                    new GameIdentifier(pair.second()));
                        },
                        GameReward.class)
                .access(Access.AUTHENTICATED);
    }

    /** Collection de badges : tout le catalogue, avec la progression de chaque compteur. */
    @Bean
    QueryDeclaration<GetBadgeCollectionRequest> playerBadges() {
        return QueryDeclaration.one("player-badges", GetBadgeCollectionRequest.class, BadgeCollection.class)
                .query((_, params) -> params.toQuery());
    }

    /** Activité journalière et séries ; la série courante est recalculée à la date de la requête. */
    @Bean
    QueryDeclaration<GetActivityRequest> playerActivity(Clock clock) {
        return QueryDeclaration.one("player-activity", GetActivityRequest.class, Activity.class)
                .query((_, params) -> params.toQuery(LocalDate.now(clock)));
    }

    /** Titres débloqués et titre porté ; le client compose le libellé. */
    @Bean
    QueryDeclaration<GetTitlesRequest> playerTitles() {
        return QueryDeclaration.one("player-titles", GetTitlesRequest.class, PlayerTitles.class)
                .query((_, params) -> params.toQuery());
    }

    /** Parties et XP par sujet (« Sujets joués »). */
    @Bean
    QueryDeclaration<GetTopicProgressionsRequest> playedTopics() {
        return QueryDeclaration.list("played-topics", GetTopicProgressionsRequest.class, TopicProgress.class)
                .query((_, params) -> params.toQuery());
    }

    /** XP et variation d'Elo gagnées par le joueur sur ces parties (lignes de l'historique). */
    @Bean
    QueryDeclaration<GetGamesXpRequest> playerGamesXp() {
        return QueryDeclaration.list("player-games-xp", GetGamesXpRequest.class, GameXp.class)
                .query((_, params) -> params.toQuery());
    }
}
