package com.joutio.bff.action.workshop;

import com.joutio.bff.shared.domain.model.OptionalTextRules;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.command.QuestionCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.QuestionContents;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Corps de {@code POST /api/topics/{topicId}/questions} : un contenu par langue (français exigé par theme), la bonne
 * réponse et l'image facultative.
 */
public record CreateQuestionRequest(@NotEmpty Map<Language, @NotNull @Valid QuestionContentInput> contents,
                                    @NotNull QuestionChoice correctAnswer,
                                    @Nullable @Size(max = MediaUrl.MAX_LENGTH) String imageUrl) {

    public QuestionCommand.CreateQuestionCommand toCommand(QuestionIdentifier questionId, TopicIdentifier topicId,
                                                           PlayerIdentifier authorId) {
        return new QuestionCommand.CreateQuestionCommand(
                questionId,
                authorId,
                topicId,
                QuestionContents.of(contents.entrySet().stream()
                        .map(content -> content.getValue().toContent(content.getKey()))
                        .toList()),
                correctAnswer,
                OptionalTextRules.of(imageUrl, MediaUrl::new));
    }
}
