package com.joutio.bff.admin.topic;

import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.ModerationNote;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Corps de {@code PUT /api/admin/topics/{topicId}/closure} : le motif communiqué à l'auteur (exposé des motifs, DSA
 * art. 17). Le sujet repasse en brouillon, publication bloquée.
 */
public record CloseTopicRequest(@NotBlank @Size(max = ModerationNote.MAX_LENGTH) String reason) {

    public TopicCommand.CloseTopicCommand toCommand(TopicIdentifier topicId, PlayerIdentifier adminId) {
        return new TopicCommand.CloseTopicCommand(topicId, adminId, new ModerationNote(reason));
    }
}
