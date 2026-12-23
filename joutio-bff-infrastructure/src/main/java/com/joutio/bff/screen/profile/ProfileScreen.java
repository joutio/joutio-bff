package com.joutio.bff.screen.profile;

import com.joutio.bff.screen.shared.EquippedTitleItem;
import com.joutio.bff.screen.shared.MatchItem;
import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.bff.screen.shared.TitleItem;
import com.joutio.player.domain.model.BannerUrl;
import com.joutio.player.domain.model.CountryCode;
import com.joutio.player.domain.model.PlayerBio;
import com.joutio.player.domain.query.PlayerPopularity;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.progression.domain.query.Activity;
import com.joutio.progression.domain.query.BadgeCollection;
import com.joutio.progression.domain.query.DuelProgress;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Function;

/**
 * Mon profil : l'identité sous la bannière, les compteurs, et les quatre onglets (Statistiques, Badges, Titres,
 * Historique). Le client tire le rang de l'Elo.
 *
 * @param player        absent tant que le profil n'est pas écrit (inscription toute fraîche)
 * @param equippedTitle le titre porté, {@code null} sans titre
 * @param rating        Elo, absent avant le premier duel classé
 * @param games         duels entre humains joués
 * @param recentTitles  les derniers titres débloqués, les plus récents d'abord
 * @param recentGames   les dernières parties, les plus récentes d'abord
 */
public record ProfileScreen(@Nullable PlayerCard player,
                            @Nullable String bannerUrl,
                            @Nullable EquippedTitleItem equippedTitle,
                            @Nullable Integer rating,
                            int peakRating,
                            @Nullable String country,
                            @Nullable String bio,
                            int games,
                            int followers,
                            int following,
                            Statistics statistics,
                            BadgeCollection badges,
                            List<TitleItem> recentTitles,
                            List<MatchItem> recentGames) {

    /** Titres de l'onglet Titres. */
    public static final int RECENT_TITLES = 5;
    /** Parties de l'onglet Historique. */
    public static final int RECENT_GAMES = 10;

    public ProfileScreen {
        recentTitles = List.copyOf(recentTitles);
        recentGames = List.copyOf(recentGames);
    }

    /**
     * L'onglet Statistiques : la série de jours joués en cours, le bilan des duels et le donut des sujets joués.
     */
    public record Statistics(int currentStreak, int wins, int draws, int losses, TopicsDonut topics) {
    }

    public static ProfileScreen of(@Nullable PlayerProfile profile,
                                   @Nullable EquippedTitleItem equippedTitle,
                                   DuelProgress duel,
                                   PlayerPopularity popularity,
                                   Activity activity,
                                   TopicsDonut topics,
                                   BadgeCollection badges,
                                   List<TitleItem> recentTitles,
                                   List<MatchItem> recentGames) {
        Integer rating = null;
        if (duel.ratedGames() > 0) {
            rating = duel.rating().value();
        }
        return new ProfileScreen(
                profile == null ? null : PlayerCard.of(profile),
                valueOf(profile, PlayerProfile::bannerUrl, BannerUrl::value),
                equippedTitle,
                rating,
                duel.peakRating().value(),
                valueOf(profile, PlayerProfile::country, CountryCode::value),
                valueOf(profile, PlayerProfile::bio, PlayerBio::value),
                gamesOf(duel),
                popularity.followers(),
                popularity.following(),
                new Statistics(activity.currentStreak(), duel.wins(), duel.draws(), duel.losses(), topics),
                badges,
                recentTitles,
                recentGames);
    }

    /** Les duels entre humains joués : le bilan les compte tous, classés ou non. */
    static int gamesOf(DuelProgress duel) {
        return duel.wins() + duel.draws() + duel.losses();
    }

    private static <V, T> @Nullable T valueOf(@Nullable PlayerProfile profile,
                                              Function<PlayerProfile, @Nullable V> field,
                                              Function<V, T> value) {
        if (profile == null) {
            return null;
        }
        V found = field.apply(profile);
        if (found == null) {
            return null;
        }
        return value.apply(found);
    }
}
