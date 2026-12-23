package com.joutio.bff.screen.shared;

import com.joutio.player.domain.model.PlayerAvatar;
import com.joutio.player.domain.query.PlayerProfile;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Un joueur tel qu'un écran le montre : pseudonyme, avatar ({@code null} : les initiales), Premium, et suspension de
 * son compte (motif et échéance restent privés).
 */
public record PlayerCard(String playerId,
                         String pseudonym,
                         @Nullable PlayerAvatar avatar,
                         boolean premium,
                         boolean suspended) {

    public static PlayerCard of(PlayerProfile profile) {
        return new PlayerCard(profile.playerId().value(), profile.pseudonym().value(), profile.avatar(),
                profile.premium(), profile.suspended());
    }

    /** Les cartes de ces profils, par identifiant de joueur. */
    public static Map<String, PlayerCard> byId(Collection<PlayerProfile> profiles) {
        return profiles.stream()
                .map(PlayerCard::of)
                .collect(Collectors.toUnmodifiableMap(PlayerCard::playerId, Function.identity()));
    }
}
