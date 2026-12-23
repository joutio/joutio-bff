package com.joutio.bff.screen.player;

import com.joutio.bff.screen.shared.EquippedTitleItem;
import com.joutio.bff.screen.shared.MatchItem;
import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.game.domain.query.HeadToHead;
import com.joutio.player.domain.model.BannerUrl;
import com.joutio.player.domain.model.CountryCode;
import com.joutio.player.domain.model.PlayerPresenceStatus;
import com.joutio.player.domain.query.PlayerPresence;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.progression.domain.query.DuelProgress;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

/**
 * La fiche d'un joueur, vue par le lecteur : son identité sous la bannière, sa présence, la relation du lecteur avec
 * lui, et leur face-à-face. Le client tire le rang de l'Elo.
 *
 * @param equippedTitle le titre porté, {@code null} sans titre
 * @param rating        Elo, absent avant son premier duel classé
 * @param lastSeenAt    dernier changement de présence, {@code null} si jamais vu
 * @param following     le lecteur le suit
 * @param blocked       le lecteur l'a bloqué
 * @param headToHead    bilan du lecteur contre lui
 * @param recentGames   leurs derniers duels, les plus récents d'abord
 */
public record PlayerScreen(PlayerCard player,
                           @Nullable String bannerUrl,
                           @Nullable EquippedTitleItem equippedTitle,
                           @Nullable Integer rating,
                           @Nullable String country,
                           PlayerPresenceStatus presence,
                           @Nullable Instant lastSeenAt,
                           boolean following,
                           boolean blocked,
                           HeadToHead headToHead,
                           List<MatchItem> recentGames) {

    /** Duels de la section Dernières parties. */
    public static final int RECENT_GAMES = 10;

    public PlayerScreen {
        recentGames = List.copyOf(recentGames);
    }

    public static PlayerScreen of(PlayerProfile profile,
                                  @Nullable EquippedTitleItem equippedTitle,
                                  DuelProgress duel,
                                  PlayerPresence presence,
                                  boolean following,
                                  boolean blocked,
                                  HeadToHead headToHead,
                                  List<MatchItem> recentGames) {
        BannerUrl banner = profile.bannerUrl();
        CountryCode country = profile.country();
        Integer rating = null;
        if (duel.ratedGames() > 0) {
            rating = duel.rating().value();
        }
        return new PlayerScreen(
                PlayerCard.of(profile),
                banner == null ? null : banner.value(),
                equippedTitle,
                rating,
                country == null ? null : country.value(),
                presence.status(),
                presence.lastSeenAt(),
                following,
                blocked,
                headToHead,
                recentGames);
    }
}
