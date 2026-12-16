package com.joutio.bff.moderation.infrastructure.in.declaration.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.Requester;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Corps de {@code reopen-topic}. */
public record ReopenTopicRequest(@NotBlank String topicId) {

    /** L'administrateur agit en staff. */
    public TopicCommand.ReopenTopicCommand toCommand(SessionPlayer admin) {
        return new TopicCommand.ReopenTopicCommand(
                new TopicIdentifier(topicId),
                Requester.staff(new PlayerIdentifier(admin.userId().value())),
                Instant.now());
    }
}
