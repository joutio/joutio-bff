package com.joutio.bff.screen.workshop;

import com.joutio.theme.domain.model.TopicAction;

import java.util.List;
import java.util.Set;

/**
 * Équipe : les membres du sujet (créateur en tête) et ce que le lecteur peut faire du sujet ({@code MANAGE_TEAM} :
 * changer un rôle, retirer ; {@code ADD_MEMBERS} : inviter).
 */
public record TeamScreen(Set<TopicAction> actions, List<TeamMemberItem> members) {
}
