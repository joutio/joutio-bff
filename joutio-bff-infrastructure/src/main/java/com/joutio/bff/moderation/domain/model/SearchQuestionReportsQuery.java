package com.joutio.bff.moderation.domain.model;

import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.query.QuestionQuery;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * La file des questions signalées demandée par la console ({@code admin-question-reports}), groupée par question : les
 * signalements ouverts et le dernier signalement d'abord par défaut, 20 par page.
 */
public record SearchQuestionReportsQuery(QuestionReportQueue queue,
                                         @Nullable String topicId,
                                         boolean suspendedOnly,
                                         QuestionReportSort sort,
                                         int page,
                                         int size) implements ValueObject {

    private static final int DEFAULT_SIZE = 20;

    public SearchQuestionReportsQuery {
        Objects.requireNonNull(queue);
        Objects.requireNonNull(sort);
    }

    /** La file demandée ; les paramètres absents prennent leur valeur par défaut. */
    public static SearchQuestionReportsQuery of(@Nullable QuestionReportQueue queue,
                                                @Nullable String topicId,
                                                @Nullable Boolean suspendedOnly,
                                                @Nullable QuestionReportSort sort,
                                                @Nullable Integer page,
                                                @Nullable Integer size) {
        return new SearchQuestionReportsQuery(
                Objects.requireNonNullElse(queue, QuestionReportQueue.OPEN),
                topicId,
                Boolean.TRUE.equals(suspendedOnly),
                Objects.requireNonNullElse(sort, QuestionReportSort.RECENT_REPORT),
                Objects.requireNonNullElse(page, 0),
                Objects.requireNonNullElse(size, DEFAULT_SIZE));
    }

    /** La recherche relayée à theme. */
    public QuestionQuery.SearchEditorQuestionsQuery toEditorQuestionsQuery() {
        String counted = "totalReports";
        if (queue == QuestionReportQueue.OPEN) {
            counted = "openReports";
        }
        List<FilterRequest> filters = new ArrayList<>();
        filters.add(SearchRules.greaterThan(counted, 0));
        if (topicId != null) {
            filters.add(SearchRules.equalTo("topicId", topicId));
        }
        if (suspendedOnly) {
            filters.add(SearchRules.equalTo("status", QuestionStatus.SUSPENDED.name()));
        }
        SortRequest order = SearchRules.descending("lastReportedAt");
        if (sort == QuestionReportSort.MOST_REPORTS) {
            order = SearchRules.descending("openReports");
        }
        return new QuestionQuery.SearchEditorQuestionsQuery(SearchRules.of(filters, order, page, size));
    }
}
