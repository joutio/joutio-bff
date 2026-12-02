package com.joutio.bff.infrastructure.in.api.request;

import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.model.QuestionRules;
import org.jspecify.annotations.Nullable;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Corps de {@code create-question} : une question rattachée au sujet {@code topicId}. Le contenu français est attendu ;
 * la liste peut porter un contenu anglais en plus.
 */
public record CreateQuestionRequest(
        @NotBlank String topicId,
        @NotEmpty @Valid List<QuestionContentRequest> contents,
        @NotNull QuestionChoice correctAnswer,
        @Nullable @Size(max = QuestionRules.MAX_IMAGE_URL_LENGTH)
        @Pattern(regexp = "^https?://.+", message = "doit être une URL http(s)") String imageUrl
) {
}
