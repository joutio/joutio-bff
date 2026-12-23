package com.joutio.bff.screen.workshop;

import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.TopicModeration;
import com.joutio.theme.domain.query.WorkshopTopic;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.joutio.bff.screen.ScreenFixtures.topic;
import static com.joutio.bff.screen.workshop.WorkshopFixtures.TOPIC;
import static org.assertj.core.api.Assertions.assertThat;

/** Mon sujet : les paliers de la feuille Titres viennent de progression, dans l'ordre, avec leur seuil. */
class WorkshopTopicScreenTest {

    @Test
    void servesTheMasteryTiersInOrderWithTheirThreshold() {
        WorkshopTopic workshop = new WorkshopTopic(topic("t1", TopicStatus.DRAFT, "Rome", "me"), null, Set.of(), false,
                0, 0, 30, TopicModeration.empty(TOPIC));

        WorkshopTopicScreen screen = WorkshopTopicScreen.of(workshop, List.of());

        assertThat(screen.tiers()).hasSize(MasteryTier.values().length);
        assertThat(screen.tiers().getFirst()).isEqualTo(new WorkshopTopicScreen.TierItem(MasteryTier.FER, 0));
        assertThat(screen.tiers().get(3)).isEqualTo(new WorkshopTopicScreen.TierItem(MasteryTier.OR, 4_000));
    }
}
