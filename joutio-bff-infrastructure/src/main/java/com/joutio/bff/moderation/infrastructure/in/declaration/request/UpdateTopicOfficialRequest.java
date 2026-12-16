package com.joutio.bff.moderation.infrastructure.in.declaration.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.Requester;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code update-topic-official}. */
public record UpdateTopicOfficialRequest(@NotBlank String topicId, boolean official) {

    /** L'administrateur agit en staff. */
    public TopicCommand.UpdateTopicOfficialCommand toCommand(SessionPlayer admin) {
        return new TopicCommand.UpdateTopicOfficialCommand(
                new TopicIdentifier(topicId),
                Requester.staff(new PlayerIdentifier(admin.userId().value())),
                official,
                Instant.now());
    }
}
