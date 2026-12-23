package com.joutio.bff.screen.workshop;

import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.model.TopicTeamRole;
import com.joutio.theme.domain.query.WorkshopTopic;
import org.jspecify.annotations.Nullable;

/**
 * Un sujet de l'atelier dans une liste.
 *
 * @param questions questions comptées au plafond du sujet
 * @param todo      questions à valider et questions signalées ; zéro pour qui ne modère pas
 */
public record WorkshopTopicItem(TopicItem topic,
                                TopicStatus status,
                                @Nullable TopicTeamRole role,
                                long questions,
                                int todo) {

    public static WorkshopTopicItem of(WorkshopTopic workshop, Language language) {
        return new WorkshopTopicItem(TopicItem.of(workshop.topic(), language), workshop.topic().status(),
                workshop.role(), workshop.countedQuestions(), workshop.todo());
    }
}
