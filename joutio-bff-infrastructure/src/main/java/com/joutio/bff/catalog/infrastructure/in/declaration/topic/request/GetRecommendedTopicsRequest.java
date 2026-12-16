package com.joutio.bff.catalog.infrastructure.in.declaration.topic.request;

import com.joutio.bff.catalog.domain.model.TopicRecommendationRules;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.query.TopicQuery;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Paramètres de {@code recommended-topics} : 1 à 3 centres d'intérêt, dans l'ordre ; {@code exclude}, les sujets déjà
 * suivis (200 au plus).
 */
public record GetRecommendedTopicsRequest(@NotNull List<TopicCategory> interests,
                                          @Nullable @Size(max = 200) List<String> exclude,
                                          @Nullable @Min(1) @Max(10) Integer perCategory) {

    /** Des centres d'intérêt absents, trop nombreux ou répétés sont refusés ({@link TopicRecommendationRules}). */
    public TopicQuery.GetRecommendedTopicsQuery toQuery() {
        return TopicRecommendationRules.query(interests, exclude, perCategory);
    }
}
