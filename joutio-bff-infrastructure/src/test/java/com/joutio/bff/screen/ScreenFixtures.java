package com.joutio.bff.screen;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.leaderboard.domain.query.LeaderboardEntry;
import com.joutio.leaderboard.domain.query.LeaderboardRank;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeStatus;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.query.Challenge;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomParticipant;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.EquippedTitle;
import com.joutio.player.domain.model.PlayerAvatar;
import com.joutio.player.domain.model.PlayerPresenceStatus;
import com.joutio.player.domain.model.Pseudonym;
import com.joutio.player.domain.query.PlayerLocker;
import com.joutio.player.domain.query.PlayerPresence;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.progression.domain.model.Badge;
import com.joutio.progression.domain.model.BadgeFamily;
import com.joutio.progression.domain.model.BadgeMetric;
import com.joutio.progression.domain.model.BadgeTier;
import com.joutio.progression.domain.model.EloRating;
import com.joutio.progression.domain.model.GameScore;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.progression.domain.model.RewardCode;
import com.joutio.progression.domain.model.WinStreak;
import com.joutio.progression.domain.model.Xp;
import com.joutio.progression.domain.query.Activity;
import com.joutio.progression.domain.query.ActivityDay;
import com.joutio.progression.domain.query.BadgeCollection;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.progression.domain.query.PlayerRewards;
import com.joutio.progression.domain.query.RewardGrant;
import com.joutio.progression.domain.query.TitleUnlock;
import com.joutio.progression.domain.query.TopicProgress;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicDescriptions;
import com.joutio.theme.domain.model.TopicName;
import com.joutio.theme.domain.model.TopicNames;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.model.TopicTeam;
import com.joutio.theme.domain.model.TopicTitles;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicCard;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Les lectures des services telles que les écrans les reçoivent, réduites à ce qui varie d'un test à l'autre. */
public final class ScreenFixtures {

    public static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");
    public static final UserIdentifier ME = new UserIdentifier("me");

    private ScreenFixtures() {
    }

    /** Un défi en attente, émis {@code minutesAgo} minutes avant {@link #NOW} ; {@code sourceGameId} : une revanche. */
    public static Challenge challenge(String id, String challengerId, String opponentId, String topicId,
                                      @Nullable String sourceGameId, long minutesAgo) {
        Instant createdAt = NOW.minusSeconds(minutesAgo * 60);
        GameIdentifier source = null;
        if (sourceGameId != null) {
            source = new GameIdentifier(sourceGameId);
        }
        return new Challenge(
                new ChallengeIdentifier(id),
                matchmakingPlayer(challengerId),
                matchmakingPlayer(opponentId),
                new com.joutio.matchmaking.domain.identifier.TopicIdentifier(topicId),
                source,
                ChallengeStatus.PENDING,
                null,
                null,
                createdAt.plusSeconds(86_400),
                createdAt.plusSeconds(3_600),
                createdAt,
                createdAt,
                0);
    }

    /** Une page de matchmaking : ces éléments, sur {@code total} en tout. */
    public static <T> SearchResponse<T> page(long total, List<T> content) {
        return new SearchResponse<>(List.copyOf(content), 0, 20, total, 1, List.of(), true, true, content.isEmpty());
    }

    /** Une salle sur {@code topicId}, ses participants nommés dans l'ordre (le premier l'a ouverte). */
    public static Room room(String id, RoomOrigin origin, RoomStatus status, String topicId, String... playerIds) {
        List<RoomParticipant> participants = new ArrayList<>();
        for (int index = 0; index < playerIds.length; index++) {
            RoomParticipantRole role = RoomParticipantRole.INITIATOR;
            if (index > 0) {
                role = RoomParticipantRole.INVITEE;
            }
            participants.add(new RoomParticipant(matchmakingPlayer(playerIds[index]), role, false, null));
        }
        return new Room(
                new RoomIdentifier(id),
                new com.joutio.matchmaking.domain.identifier.TopicIdentifier(topicId),
                origin,
                null,
                null,
                status,
                participants,
                null,
                NOW,
                NOW.plusSeconds(600),
                null,
                NOW,
                0);
    }

    /** La carte d'un sujet publié, nommé en français et, si {@code nameEn} est donné, en anglais. */
    public static TopicCard card(String topicId, TopicCategory category, String nameFr, @Nullable String nameEn) {
        TopicNames names = new TopicNames(Map.of(Language.FR, new TopicName(nameFr)));
        if (nameEn != null) {
            names = names.with(Language.EN, new TopicName(nameEn));
        }
        return new TopicCard(
                new TopicIdentifier(topicId),
                names,
                TopicDescriptions.NONE,
                category,
                null,
                null,
                0,
                0,
                0,
                TopicStatus.PUBLISHED,
                false,
                new com.joutio.theme.domain.identifier.PlayerIdentifier("creator"),
                TopicTitles.NONE);
    }

    public static PlayerProfile profile(String playerId, String pseudonym, boolean premium) {
        return PlayerProfile.builder()
                .playerId(new PlayerIdentifier(playerId))
                .pseudonym(new Pseudonym(pseudonym))
                .premium(premium)
                .build();
    }

    /** Le bilan des duels du joueur : Elo, meilleur Elo, duels classés et bilan V/N/D. */
    public static DuelProgress duel(String playerId, int rating, int peak, int ratedGames, int wins, int draws,
                                    int losses) {
        return new DuelProgress(progressionPlayer(playerId), new EloRating(rating), new EloRating(peak), ratedGames,
                wins, draws, losses, new WinStreak(0, 0), new GameScore(0), 0);
    }

    /** L'activité du joueur : série en cours, record, jours actifs, et ces jours joués. */
    public static Activity activity(String playerId, int currentStreak, int longestStreak, ActivityDay... days) {
        return new Activity(progressionPlayer(playerId), currentStreak, longestStreak, null, days.length,
                List.of(days));
    }

    /** La collection de badges : la seule famille Assiduité, son bronze à {@code progress} jours sur 7. */
    public static BadgeCollection badges(int progress, boolean earned) {
        BadgeCollection.Item bronze = new BadgeCollection.Item(Badge.ASSIDUITY_BRONZE, "Régulier", BadgeTier.BRONZE,
                BadgeMetric.DAILY_STREAK, 7, earned, progress, null);
        return new BadgeCollection(earned ? 1 : 0, 1,
                List.of(new BadgeCollection.Family(BadgeFamily.ASSIDUITY, List.of(bronze))));
    }

    /** Les récompenses du joueur ; {@code micah} : l'avatar Micah débloqué. */
    public static PlayerRewards rewards(String playerId, boolean micah) {
        if (!micah) {
            return PlayerRewards.initial(progressionPlayer(playerId));
        }
        return new PlayerRewards(progressionPlayer(playerId),
                List.of(new RewardGrant(RewardCode.MICAH_AVATAR, Badge.ASSIDUITY_BRONZE, NOW)), 1);
    }

    /** La progression du joueur dans un sujet. */
    public static TopicProgress topicProgress(String playerId, String topicId, int xp, int games) {
        return new TopicProgress(progressionPlayer(playerId),
                new com.joutio.progression.domain.identifier.TopicIdentifier(topicId), new Xp(xp), games, 0);
    }

    /** Un titre débloqué par le joueur, à {@link #NOW}. */
    public static TitleUnlock title(String playerId, String topicId, MasteryTier tier) {
        return new TitleUnlock(progressionPlayer(playerId),
                new com.joutio.progression.domain.identifier.TopicIdentifier(topicId), tier, NOW);
    }

    /** Le casier du joueur : l'avatar et le titre portés, s'il y en a. */
    public static PlayerLocker locker(String playerId, @Nullable PlayerAvatar avatar, @Nullable EquippedTitle title) {
        PlayerLocker empty = PlayerLocker.empty(new PlayerIdentifier(playerId));
        return new PlayerLocker(empty.playerId(), avatar, title, empty.rewarded(), empty.premium(), empty.styles(), 0);
    }

    /** Un sujet de theme, nommé en français, créé par {@code creatorId}, seul membre de son équipe. */
    public static Topic topic(String topicId, TopicStatus status, String nameFr, String creatorId) {
        com.joutio.theme.domain.identifier.PlayerIdentifier creator =
                new com.joutio.theme.domain.identifier.PlayerIdentifier(creatorId);
        return Topic.builder()
                .topicId(new TopicIdentifier(topicId))
                .names(new TopicNames(Map.of(Language.FR, new TopicName(nameFr))))
                .descriptions(TopicDescriptions.NONE)
                .category(TopicCategory.HISTORY)
                .status(status)
                .creatorId(creator)
                .updatedBy(creator)
                .titles(TopicTitles.NONE)
                .createdAt(NOW)
                .updatedAt(NOW)
                .team(TopicTeam.createdBy(creator))
                .build();
    }

    /** Un joueur à ce rang du classement d'un sujet, avec cette XP. */
    public static LeaderboardRank rank(String topicId, String playerId, int xp, int rank) {
        return new LeaderboardRank(new LeaderboardEntry(
                new com.joutio.leaderboard.domain.identifier.TopicIdentifier(topicId),
                new com.joutio.leaderboard.domain.identifier.PlayerIdentifier(playerId),
                new com.joutio.leaderboard.domain.model.Xp(xp),
                null), rank);
    }

    public static PlayerPresence presence(String playerId, PlayerPresenceStatus status) {
        return new PlayerPresence(new PlayerIdentifier(playerId), status, NOW, 0);
    }

    private static com.joutio.progression.domain.identifier.PlayerIdentifier progressionPlayer(String id) {
        return new com.joutio.progression.domain.identifier.PlayerIdentifier(id);
    }

    private static com.joutio.matchmaking.domain.identifier.PlayerIdentifier matchmakingPlayer(String id) {
        return new com.joutio.matchmaking.domain.identifier.PlayerIdentifier(id);
    }
}
