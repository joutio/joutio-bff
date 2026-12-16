package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.model.TopicTeamRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/** Corps de {@code update-topic-member-role} : la commande porte le Premium du membre, préparé par l'appelant. */
public record UpdateTopicMemberRoleRequest(@NotBlank String topicId, @NotBlank String userId, @NotNull TopicTeamRole role) {

    public TopicCommand.UpdateTopicMemberRoleCommand toCommand(Requester requester, boolean memberPremium) {
        return new TopicCommand.UpdateTopicMemberRoleCommand(
                new TopicIdentifier(topicId),
                requester,
                new PlayerIdentifier(userId),
                role,
                memberPremium,
                Instant.now());
    }
}
