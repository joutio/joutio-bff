package com.joutio.bff.topic.domain.command;

import com.joutio.bff.shared.domain.model.Caller;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicDescriptions;
import com.joutio.theme.domain.model.TopicNames;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

/** Un brouillon de sujet ({@code create-topic}) ; un administrateur ({@code caller.admin()}) crée un sujet « Officiel ». */
@Command
public record CreateTopicCommand(
        Caller caller,
        TopicNames names,
        TopicDescriptions descriptions,
        TopicCategory category,
        @Nullable MediaUrl imageUrl) {
}
