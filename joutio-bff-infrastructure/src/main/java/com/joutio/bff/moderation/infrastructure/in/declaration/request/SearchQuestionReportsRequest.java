package com.joutio.bff.moderation.infrastructure.in.declaration.request;

import com.joutio.bff.moderation.domain.model.QuestionReportQueue;
import com.joutio.bff.moderation.domain.model.QuestionReportSort;
import com.joutio.bff.moderation.domain.model.SearchQuestionReportsQuery;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/** Paramètres de {@code admin-question-reports} : la file des questions signalées, groupée par question. */
public record SearchQuestionReportsRequest(@Nullable QuestionReportQueue status,
                                           @Nullable String topicId,
                                           @Nullable Boolean suspended,
                                           @Nullable QuestionReportSort sort,
                                           @Nullable @Min(0) Integer page,
                                           @Nullable @Min(1) @Max(100) Integer size) {

    public SearchQuestionReportsQuery toQuery() {
        return SearchQuestionReportsQuery.of(
                status,
                topicId,
                suspended,
                sort,
                page,
                size);
    }
}
