package com.joutio.bff.screen.topic;

import com.joutio.bff.screen.shared.LeaderboardRowItem;
import com.joutio.bff.screen.shared.MasteryItem;
import com.joutio.bff.screen.shared.MatchItem;
import com.joutio.bff.screen.shared.TopicTitleText;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.model.EquippedTitle;
import com.joutio.player.domain.query.PlayerTopicFollow;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.progression.domain.query.TitleUnlock;
import com.joutio.progression.domain.query.TopicProgress;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicDescription;
import com.joutio.theme.domain.model.TopicName;
import com.joutio.theme.domain.model.TopicTeamRole;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicPopularity;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * La fiche d'un sujet publié, pour le joueur.
 *
 * @param name            nom dans la langue du joueur (repli sur le français)
 * @param description     description dans la langue du joueur (repli sur le français), {@code null} sans description
 * @param followers       abonnés du sujet
 * @param questions       questions approuvées
 * @param following       le joueur suit le sujet
 * @param role            rôle du joueur dans l'équipe (« Modifier le sujet »), {@code null} hors de l'équipe
 * @param mastery         maîtrise du joueur dans le sujet
 * @param playedQuestions questions distinctes du sujet auxquelles le joueur a répondu
 * @param leaderboard     top 10 du classement depuis toujours, mondial
 * @param me              la ligne du joueur dans ce classement, {@code null} sans XP dans le sujet
 * @param recentGames     les 10 dernières parties du joueur dans le sujet
 * @param titles          les 7 titres du sujet, du Fer au Diamant
 */
public record TopicScreen(String topicId,
                          String name,
                          @Nullable String description,
                          TopicCategory category,
                          @Nullable String bannerUrl,
                          @Nullable String pictogramUrl,
                          boolean official,
                          boolean closed,
                          int followers,
                          int questions,
                          boolean following,
                          @Nullable TopicTeamRole role,
                          MasteryItem mastery,
                          int playedQuestions,
                          List<LeaderboardRowItem> leaderboard,
                          @Nullable LeaderboardRowItem me,
                          List<MatchItem> recentGames,
                          List<TopicTitleItem> titles) {

    public static final int LEADERBOARD = 10;
    public static final int RECENT_GAMES = 10;

    /** Ce que la fiche lit chez les services, pour le joueur {@code playerId}. */
    record Parts(String playerId,
                 Language language,
                 Topic topic,
                 @Nullable TopicPopularity popularity,
                 @Nullable PlayerTopicFollow follow,
                 TopicProgress progress,
                 int playedQuestions,
                 List<TitleUnlock> unlocks,
                 @Nullable EquippedTitle worn,
                 List<LeaderboardRowItem> leaderboard,
                 @Nullable LeaderboardRowItem me,
                 List<MatchItem> recentGames) {
    }

    static TopicScreen of(Parts parts) {
        Topic topic = parts.topic();
        TopicPopularity popularity = parts.popularity();
        return new TopicScreen(
                topic.topicId().value(),
                nameOf(topic, parts.language()),
                descriptionOf(topic, parts.language()),
                topic.category(),
                urlOf(topic.bannerUrl()),
                urlOf(topic.pictogramUrl()),
                topic.official(),
                topic.closed(),
                popularity == null ? 0 : popularity.followers(),
                popularity == null ? 0 : popularity.approvedQuestions(),
                parts.follow() != null && parts.follow().followed(),
                topic.team().roleOf(new PlayerIdentifier(parts.playerId())),
                MasteryItem.of(parts.progress().xp()),
                parts.playedQuestions(),
                parts.leaderboard(),
                parts.me(),
                parts.recentGames(),
                titlesOf(parts));
    }

    private static List<TopicTitleItem> titlesOf(Parts parts) {
        Map<MasteryTier, Instant> unlocked = new HashMap<>();
        for (TitleUnlock unlock : parts.unlocks()) {
            unlocked.put(unlock.tier(), unlock.unlockedAt());
        }
        List<TopicTitleItem> titles = new ArrayList<>();
        for (MasteryTier tier : MasteryTier.values()) {
            titles.add(new TopicTitleItem(
                    tier,
                    TopicTitleText.of(parts.topic().titles(), tier, parts.language()),
                    tier.xpThreshold(),
                    unlocked.get(tier),
                    worn(parts, tier)));
        }
        return List.copyOf(titles);
    }

    private static boolean worn(Parts parts, MasteryTier tier) {
        EquippedTitle worn = parts.worn();
        return worn != null
                && worn.topicId().value().equals(parts.topic().topicId().value())
                && worn.tier().value().equals(tier.name());
    }

    private static String nameOf(Topic topic, Language language) {
        TopicName name = topic.names().in(language);
        if (name == null) {
            name = topic.names().french();
        }
        return name.value();
    }

    private static @Nullable String descriptionOf(Topic topic, Language language) {
        TopicDescription description = topic.descriptions().in(language);
        if (description == null) {
            description = topic.descriptions().in(Language.FR);
        }
        return description == null ? null : description.value();
    }

    private static @Nullable String urlOf(@Nullable MediaUrl url) {
        return url == null ? null : url.value();
    }
}
