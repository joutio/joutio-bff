package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.query.Access;
import com.joutio.bff.application.query.PairKey;
import com.joutio.bff.application.query.Query;
import com.joutio.progression.domain.event.BadgeProgressEvent;
import com.joutio.progression.domain.event.DuelProgressEvent;
import com.joutio.progression.domain.event.TopicProgressEvent;
import com.joutio.progression.domain.identifier.GameIdentifier;
import com.joutio.progression.domain.identifier.PlayerIdentifier;
import com.joutio.progression.domain.identifier.TopicIdentifier;
import com.joutio.progression.domain.query.BadgeProgress;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.progression.domain.query.GameReward;
import com.joutio.progression.domain.query.GameRewardEvent;
import com.joutio.progression.domain.query.PlayerRewards;
import com.joutio.progression.domain.query.PlayerRewardsEvent;
import com.joutio.progression.domain.query.ProgressionQuery;
import com.joutio.progression.domain.query.RewardQuery;
import com.joutio.progression.domain.query.TopicProgress;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Progression : Elo et bilan des duels, badges, récompenses, maîtrise par sujet, ce qu'une partie a rapporté. */
@Configuration(proxyBeanMethods = false)
public class ProgressionCatalog {

    /** Elo, meilleur Elo et bilan des duels humains ; Elo de départ à la version -1 avant tout duel. */
    @Bean
    Query<DuelProgress, DuelProgressEvent> duelProgress() {
        return Query.events("duel-progress",
                        key -> new ProgressionQuery.GetDuelProgressQuery(new PlayerIdentifier(key)),
                        DuelProgress.class,
                        DuelProgress::version,
                        DuelProgressEvent.class)
                .access(Access.AUTHENTICATED);
    }

    /** Compteurs des badges et badges acquis ; vides à la version -1. */
    @Bean
    Query<BadgeProgress, BadgeProgressEvent> badgeProgress() {
        return Query.events("badge-progress",
                        key -> new ProgressionQuery.GetBadgeProgressQuery(new PlayerIdentifier(key)),
                        BadgeProgress.class,
                        BadgeProgress::version,
                        BadgeProgressEvent.class)
                .access(Access.AUTHENTICATED);
    }

    /** Récompenses débloquées, chacune avec le badge qui l'a ouverte ; le catalogue est dans le client. */
    @Bean
    Query<PlayerRewards, PlayerRewardsEvent> rewards() {
        return Query.events("rewards",
                        key -> new RewardQuery.GetRewardsQuery(new PlayerIdentifier(key)),
                        PlayerRewards.class,
                        PlayerRewards::version,
                        PlayerRewardsEvent.class)
                .access(Access.SELF);
    }

    /** Progression d'un joueur dans un sujet, clé {@code joueur:sujet} ; 0 XP à la version -1. */
    @Bean
    Query<TopicProgress, TopicProgressEvent> topicProgress() {
        return Query.events("topic-progress",
                        key -> {
                            PairKey pair = PairKey.parse(key);
                            return new ProgressionQuery.GetTopicProgressQuery(
                                    new PlayerIdentifier(pair.first()),
                                    new TopicIdentifier(pair.second()));
                        },
                        TopicProgress.class,
                        TopicProgress::version,
                        TopicProgressEvent.class)
                .access(Access.AUTHENTICATED);
    }

    /**
     * Ce qu'une partie a rapporté à un joueur, clé {@code joueur:partie}, {@code null} tant que rien n'est compté ;
     * lue aussi pour l'adversaire.
     */
    @Bean
    Query<GameReward, GameRewardEvent> gameReward() {
        return Query.events("game-reward",
                        key -> {
                            PairKey pair = PairKey.parse(key);
                            return new ProgressionQuery.GetGameRewardQuery(
                                    new PlayerIdentifier(pair.first()),
                                    new GameIdentifier(pair.second()));
                        },
                        GameReward.class,
                        GameReward::version,
                        GameRewardEvent.class)
                .access(Access.AUTHENTICATED);
    }
}
