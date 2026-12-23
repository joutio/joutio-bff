package com.joutio.bff.screen.home;

import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.progression.domain.query.Activity;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.theme.domain.query.TopicCard;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * L'Accueil : l'en-tête du joueur et les rails de sujets publiés.
 *
 * @param pseudonym absent tant que le profil n'est pas écrit (inscription toute fraîche)
 * @param premium   Premium effectif du joueur connecté
 * @param rating    Elo, absent avant le premier duel classé
 * @param streak    série de jours actifs en cours
 * @param trending  « En ce moment »
 * @param fresh     les derniers sujets publiés
 */
public record HomeScreen(@Nullable String pseudonym,
                         boolean premium,
                         @Nullable Integer rating,
                         int streak,
                         List<TopicItem> trending,
                         List<TopicItem> fresh) {

    /** Taille de chaque rail. */
    public static final int RAIL_SIZE = 10;

    public HomeScreen {
        trending = List.copyOf(trending);
        fresh = List.copyOf(fresh);
    }

    public static HomeScreen of(@Nullable PlayerProfile profile,
                                boolean premium,
                                PlayerSettings settings,
                                DuelProgress duel,
                                Activity activity,
                                List<TopicCard> trending,
                                List<TopicCard> fresh) {
        Language language = settings.language();
        String pseudonym = null;
        if (profile != null) {
            pseudonym = profile.pseudonym().value();
        }
        Integer rating = null;
        if (duel.ratedGames() > 0) {
            rating = duel.rating().value();
        }
        return new HomeScreen(
                pseudonym,
                premium,
                rating,
                activity.currentStreak(),
                TopicItem.of(trending, language),
                TopicItem.of(fresh, language));
    }
}
