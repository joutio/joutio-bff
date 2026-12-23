package com.joutio.bff.screen.shared;

import com.joutio.player.domain.model.CountryCode;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.progression.domain.query.DuelProgress;
import org.jspecify.annotations.Nullable;

/**
 * Un joueur tel qu'un écran de duel le montre (salon, recherche, arène, résultat) : sa carte, son Elo, dont le client
 * tire le cadre de son rang, et son pays. Le bot n'a ni Elo ni pays.
 *
 * @param rating  Elo du joueur, {@code null} pour le bot
 * @param country pays (ISO 3166-1 alpha-2), {@code null} s'il ne l'a pas renseigné
 */
public record DuelPlayerCard(PlayerCard player, @Nullable Integer rating, @Nullable String country) {

    /** Un joueur humain : son profil et son bilan des duels. */
    public static DuelPlayerCard human(PlayerProfile profile, DuelProgress duel) {
        return new DuelPlayerCard(PlayerCard.of(profile), duel.rating().value(), countryOf(profile.country()));
    }

    /** Le bot : son profil (compte système), sans Elo. */
    public static DuelPlayerCard bot(PlayerProfile profile) {
        return new DuelPlayerCard(PlayerCard.of(profile), null, null);
    }

    public String playerId() {
        return player.playerId();
    }

    private static @Nullable String countryOf(@Nullable CountryCode country) {
        if (country == null) {
            return null;
        }
        return country.value();
    }
}
