package com.joutio.bff.screen.shared;

import com.joutio.player.domain.model.PlayerPresenceStatus;
import com.joutio.player.domain.query.PlayerPresence;
import com.joutio.player.domain.query.PlayerProfile;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Un joueur dans une liste (social, recherche) : sa carte et sa présence. */
public record PlayerRowItem(PlayerCard player, PlayerPresenceStatus presence) {

    /** Les lignes de ces joueurs, dans l'ordre de {@code playerIds} ; un joueur sans profil est omis. */
    public static List<PlayerRowItem> of(List<String> playerIds,
                                         List<PlayerProfile> profiles,
                                         List<PlayerPresence> presences) {
        Map<String, PlayerCard> cards = PlayerCard.byId(profiles);
        Map<String, PlayerPresenceStatus> statuses = presences.stream()
                .collect(Collectors.toUnmodifiableMap(presence -> presence.playerId().value(), PlayerPresence::status));
        return playerIds.stream()
                .map(cards::get)
                .filter(Objects::nonNull)
                .map(card -> new PlayerRowItem(card,
                        statuses.getOrDefault(card.playerId(), PlayerPresenceStatus.OFFLINE)))
                .toList();
    }
}
