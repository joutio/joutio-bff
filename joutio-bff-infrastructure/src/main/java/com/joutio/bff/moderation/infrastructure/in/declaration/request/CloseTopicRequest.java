package com.joutio.bff.moderation.infrastructure.in.declaration.request;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.ModerationNote;
import com.joutio.theme.domain.model.Requester;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** Corps de {@code close-topic} : motif communiqué à l'auteur (exposé des motifs, DSA art. 17). */
public record CloseTopicRequest(@NotBlank String topicId,
                                @NotBlank @Size(max = ModerationNote.MAX_LENGTH) String reason) {

    /** L'administrateur agit en staff. */
    public TopicCommand.CloseTopicCommand toCommand(SessionPlayer admin) {
        return new TopicCommand.CloseTopicCommand(
                new TopicIdentifier(topicId),
                Requester.staff(new PlayerIdentifier(admin.userId().value())),
                new ModerationNote(reason),
                Instant.now());
    }
}
