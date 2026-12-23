package com.joutio.bff.admin.question;

import com.joutio.theme.domain.model.QuestionDifficulty;
import com.joutio.theme.domain.model.QuestionStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Paramètres de {@code GET /api/admin/questions} : {@code q} cherche chacun de ses mots dans les textes, sans accents
 * ni casse ; les plus récemment modifiées d'abord par défaut, 20 par page.
 */
public record AdminQuestionsScreenRequest(@Nullable @Size(max = 100) String q,
                                    @Nullable String topicId,
                                    @Nullable QuestionStatus status,
                                    @Nullable QuestionDifficulty difficulty,
                                    @Nullable Boolean reportedOnly,
                                    @Nullable QuestionSort sort,
                                    @Nullable @Min(0) Integer page,
                                    @Nullable @Min(1) @Max(100) Integer size) {
}
