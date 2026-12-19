package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.topic.domain.command.AuthorCommand.CreateQuestionCommand;
import com.joutio.bff.topic.domain.model.MediaUrlRules;
import com.joutio.bff.topic.domain.model.QuestionContentRules;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.QuestionContent;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

/**
 * Corps de {@code create-question} : une question rattachée au sujet {@code topicId}. Le contenu français est attendu ;
 * la liste peut porter un contenu anglais en plus.
 */
public record CreateQuestionRequest(
        @NotBlank String topicId,
        @NotEmpty @Valid List<QuestionContentInput> contents,
        @NotNull QuestionChoice correctAnswer,
        @Nullable @Size(max = MediaUrl.MAX_LENGTH)
        @Pattern(regexp = "^https?://.+", message = "doit être une URL http(s)") String imageUrl
) {

    /** Un seul contenu par langue ({@link QuestionContentRules}). */
    public CreateQuestionCommand toCommand(SessionPlayer author, Instant at) {
        List<QuestionContent> questionContents = contents.stream()
                .map(QuestionContentInput::toContent)
                .toList();
        return new CreateQuestionCommand(
                author,
                new TopicIdentifier(topicId),
                QuestionContentRules.contents(questionContents),
                correctAnswer,
                MediaUrlRules.of(imageUrl),
                at);
    }
}
