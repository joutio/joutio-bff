package com.joutio.bff.moderation.infrastructure.in.declaration.request;

import com.joutio.bff.moderation.domain.model.QuestionSort;
import com.joutio.bff.moderation.domain.model.SearchQuestionsQuery;
import com.joutio.theme.domain.model.QuestionDifficulty;
import com.joutio.theme.domain.model.QuestionStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/** Paramètres de {@code admin-questions} : le catalogue complet ; {@code q} cherche dans les textes, sans accents ni casse. */
public record SearchQuestionsRequest(@Nullable String q,
                                     @Nullable String topicId,
                                     @Nullable QuestionStatus status,
                                     @Nullable QuestionDifficulty difficulty,
                                     @Nullable Boolean reportedOnly,
                                     @Nullable QuestionSort sort,
                                     @Nullable @Min(0) Integer page,
                                     @Nullable @Min(1) @Max(100) Integer size) {

    public SearchQuestionsQuery toQuery() {
        return SearchQuestionsQuery.of(
                q,
                topicId,
                status,
                difficulty,
                reportedOnly,
                sort,
                page,
                size);
    }
}
