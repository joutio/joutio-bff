package com.joutio.bff.topic.domain.model;

import org.jmolecules.ddd.types.ValueObject;

/**
 * Plafonds de création d'un plan, gratuit et Premium (design/specs/screens/creation.md § 3) : sujets publiés par
 * créateur et questions par sujet. 0 = illimité.
 */
public record CreationLimits(int publishedTopics,
                             int premiumPublishedTopics,
                             int questionsPerTopic,
                             int premiumQuestionsPerTopic) implements ValueObject {

    /** Plafond de sujets publiés du plan ({@link Integer#MAX_VALUE} = illimité). */
    public int maxPublishedTopics(boolean premium) {
        if (premium) {
            return limit(premiumPublishedTopics);
        }
        return limit(publishedTopics);
    }

    /** Plafond de questions d'un sujet du plan ({@link Integer#MAX_VALUE} = illimité). */
    public int maxQuestionsPerTopic(boolean premium) {
        if (premium) {
            return limit(premiumQuestionsPerTopic);
        }
        return limit(questionsPerTopic);
    }

    private static int limit(int configured) {
        if (configured <= 0) {
            return Integer.MAX_VALUE;
        }
        return configured;
    }
}
