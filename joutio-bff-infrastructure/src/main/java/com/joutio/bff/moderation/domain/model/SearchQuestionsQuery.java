package com.joutio.bff.moderation.domain.model;

import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;
import com.joutio.theme.domain.model.QuestionDifficulty;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.model.SearchText;
import com.joutio.theme.domain.query.QuestionQuery;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Le catalogue complet des questions demandé par la console ({@code admin-questions}) : {@code text} cherche dans les
 * textes, sans accents ni casse ; les plus récemment modifiées d'abord par défaut, 20 par page.
 */
public record SearchQuestionsQuery(@Nullable String text,
                                   @Nullable String topicId,
                                   @Nullable QuestionStatus status,
                                   @Nullable QuestionDifficulty difficulty,
                                   boolean reportedOnly,
                                   QuestionSort sort,
                                   int page,
                                   int size) implements ValueObject {

    private static final int DEFAULT_SIZE = 20;

    public SearchQuestionsQuery {
        Objects.requireNonNull(sort);
    }

    /** La recherche demandée ; les paramètres absents prennent leur valeur par défaut. */
    public static SearchQuestionsQuery of(@Nullable String text,
                                          @Nullable String topicId,
                                          @Nullable QuestionStatus status,
                                          @Nullable QuestionDifficulty difficulty,
                                          @Nullable Boolean reportedOnly,
                                          @Nullable QuestionSort sort,
                                          @Nullable Integer page,
                                          @Nullable Integer size) {
        return new SearchQuestionsQuery(
                text,
                topicId,
                status,
                difficulty,
                Boolean.TRUE.equals(reportedOnly),
                Objects.requireNonNullElse(sort, QuestionSort.RECENT_UPDATED),
                Objects.requireNonNullElse(page, 0),
                Objects.requireNonNullElse(size, DEFAULT_SIZE));
    }

    /** La recherche relayée à theme. */
    public QuestionQuery.SearchEditorQuestionsQuery toEditorQuestionsQuery() {
        List<FilterRequest> filters = new ArrayList<>();
        if (text != null && !text.isBlank()) {
            filters.add(SearchRules.contains("searchText", SearchText.of(text).value()));
        }
        if (topicId != null) {
            filters.add(SearchRules.equalTo("topicId", topicId));
        }
        if (status != null) {
            filters.add(SearchRules.equalTo("status", status.name()));
        }
        if (difficulty != null) {
            filters.add(SearchRules.equalTo("difficulty", difficulty.name()));
        }
        if (reportedOnly) {
            filters.add(SearchRules.greaterThan("totalReports", 0));
        }
        SortRequest order = SearchRules.descending("updatedAt");
        if (sort == QuestionSort.RECENT_CREATED) {
            order = SearchRules.descending("createdAt");
        }
        return new QuestionQuery.SearchEditorQuestionsQuery(SearchRules.of(filters, order, page, size));
    }
}
