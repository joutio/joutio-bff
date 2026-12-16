package com.joutio.bff.topic.domain.command;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.QuestionContents;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

/** Une question en attente dans un sujet ({@code create-question}) ; un administrateur la crée en staff. */
@Command
public record CreateQuestionCommand(
        SessionPlayer player,
        TopicIdentifier topicId,
        QuestionContents contents,
        QuestionChoice correctAnswer,
        @Nullable MediaUrl imageUrl) {
}
