package com.joutio.bff.admin.question;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/**
 * Paramètres de {@code GET /api/admin/question-reports} : la file des questions signalées, groupée par question ;
 * signalements ouverts et dernier signalement d'abord par défaut, 20 par page.
 */
public record AdminQuestionReportsScreenRequest(@Nullable QuestionReportQueue queue,
                                          @Nullable String topicId,
                                          @Nullable Boolean suspendedOnly,
                                          @Nullable QuestionReportSort sort,
                                          @Nullable @Min(0) Integer page,
                                          @Nullable @Min(1) @Max(100) Integer size) {
}
