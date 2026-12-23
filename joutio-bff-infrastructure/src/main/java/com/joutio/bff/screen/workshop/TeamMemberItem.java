package com.joutio.bff.screen.workshop;

import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.model.TopicTeam;
import com.joutio.theme.domain.model.TopicTeamRole;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Un membre de l'équipe d'un sujet. */
public record TeamMemberItem(PlayerCard player, TopicTeamRole role) {

    /** Les membres de l'équipe, par rôle (créateur en tête), puis par pseudonyme ; un joueur sans profil est omis. */
    public static List<TeamMemberItem> of(TopicTeam team, List<PlayerProfile> profiles) {
        Map<String, PlayerCard> cards = PlayerCard.byId(profiles);
        return team.members().entrySet().stream()
                .filter(member -> cards.containsKey(member.getKey().value()))
                .map(member -> new TeamMemberItem(cards.get(member.getKey().value()), member.getValue()))
                .sorted(Comparator.comparing(TeamMemberItem::role)
                        .thenComparing(member -> member.player().pseudonym(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** Les identifiants des membres, pour lire leurs profils. */
    public static List<String> idsOf(TopicTeam team) {
        return team.members().keySet().stream().map(PlayerIdentifier::value).toList();
    }
}
