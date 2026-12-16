package com.joutio.bff.catalog.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.query.TopicQuery;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Les sujets recommandés ({@code recommended-topics}) : 1 à 3 centres d'intérêt distincts ({@code 400} sinon), sans
 * exclusion par défaut, 3 sujets par centre d'intérêt par défaut.
 */
public final class TopicRecommendationRules {

    /** Centres d'intérêt au plus. */
    public static final int MAX_INTERESTS = 3;

    private static final int DEFAULT_PER_CATEGORY = 3;

    private TopicRecommendationRules() {
    }

    public static TopicQuery.GetRecommendedTopicsQuery query(List<TopicCategory> interests,
                                                             @Nullable List<String> exclude,
                                                             @Nullable Integer perCategory) {
        boolean distinct = Set.copyOf(interests).size() == interests.size();
        if (interests.isEmpty() || interests.size() > MAX_INTERESTS || !distinct) {
            throw BffError.INVALID_INTERESTS.problem("One to three distinct interests are required");
        }
        List<TopicIdentifier> excluded = Objects.requireNonNullElse(exclude, List.<String>of())
                .stream()
                .map(TopicIdentifier::new)
                .toList();
        return new TopicQuery.GetRecommendedTopicsQuery(
                interests,
                excluded,
                Objects.requireNonNullElse(perCategory, DEFAULT_PER_CATEGORY));
    }
}
