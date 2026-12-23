package com.joutio.bff.action.workshop;

import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.TopicTeamRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Corps de {@code POST /api/topics/{topicId}/members} : theme lit le Premium du membre côté commande. */
public record AddTopicMemberRequest(@NotBlank @Size(max = 255) String playerId, @NotNull TopicTeamRole role) {

    public TopicCommand.AddTopicMemberCommand toCommand(TopicIdentifier topicId, PlayerIdentifier requesterId) {
        return new TopicCommand.AddTopicMemberCommand(topicId, requesterId, new PlayerIdentifier(playerId), role);
    }
}
