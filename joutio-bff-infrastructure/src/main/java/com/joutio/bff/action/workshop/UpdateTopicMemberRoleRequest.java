package com.joutio.bff.action.workshop;

import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.TopicTeamRole;
import jakarta.validation.constraints.NotNull;

/** Corps de {@code PUT /api/topics/{topicId}/members/{playerId}/role}. */
public record UpdateTopicMemberRoleRequest(@NotNull TopicTeamRole role) {

    public TopicCommand.UpdateTopicMemberRoleCommand toCommand(TopicIdentifier topicId, PlayerIdentifier requesterId,
                                                               PlayerIdentifier memberId) {
        return new TopicCommand.UpdateTopicMemberRoleCommand(topicId, requesterId, memberId, role);
    }
}
