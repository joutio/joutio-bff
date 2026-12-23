package com.joutio.bff.screen.workshop;

import com.joutio.theme.domain.model.PlayableQuestions;
import com.joutio.theme.domain.model.PlayerPlan;
import com.joutio.theme.domain.query.CreationQuota;

/**
 * Les plafonds de création du joueur et où il en est.
 *
 * @param premiumMaxPublishedTopics le plafond de sujets publiés de Premium (l'accroche des sujets gelés)
 * @param minimumPlayableQuestions les questions jouables qu'un brouillon doit compter pour être publié
 * @param frozen plus de sujets publiés que son offre n'en permet (fin du Premium) : ses sujets publiés sont gelés
 */
public record CreationQuotaItem(boolean premium,
                                long publishedTopics,
                                int maxPublishedTopics,
                                int premiumMaxPublishedTopics,
                                int maxQuestionsPerTopic,
                                int minimumPlayableQuestions,
                                boolean frozen) {

    public static CreationQuotaItem of(CreationQuota quota) {
        return new CreationQuotaItem(quota.plan() == PlayerPlan.PREMIUM, quota.publishedTopics(),
                quota.maxPublishedTopics(), quota.premiumMaxPublishedTopics(), quota.maxQuestionsPerTopic(),
                PlayableQuestions.MINIMUM, quota.frozen());
    }
}
