package com.joutio.bff.screen.workshop;

import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.theme.domain.model.MediaUrl;
import com.joutio.theme.domain.model.ModerationNote;
import com.joutio.theme.domain.model.PlayableQuestions;
import com.joutio.theme.domain.model.TopicAction;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicDescriptions;
import com.joutio.theme.domain.model.TopicNames;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.model.TopicTeamRole;
import com.joutio.theme.domain.model.TopicTitles;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.WorkshopTopic;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Mon sujet : le sujet dans toutes ses langues, ce que le lecteur peut en faire, ses compteurs et son équipe.
 *
 * @param actions        ce que le lecteur peut faire du sujet, jugé par theme : un bouton affiché est une commande
 *                       acceptée
 * @param frozen         sujet publié d'un créateur au-delà de son offre : plus rien ne s'y modifie
 * @param playable       questions jouables (approuvées dans la langue la mieux fournie) et le minimum pour publier
 * @param questions      questions comptées au plafond, et ce plafond
 * @param moderationTodo questions à valider et questions signalées ; zéro pour qui ne modère pas
 * @param tiers          les paliers de maîtrise du Fer au Diamant et leur seuil d'XP, que la feuille Titres affiche
 */
public record WorkshopTopicScreen(String topicId,
                                  TopicNames names,
                                  TopicDescriptions descriptions,
                                  TopicCategory category,
                                  @Nullable String bannerUrl,
                                  @Nullable String pictogramUrl,
                                  TopicTitles titles,
                                  TopicStatus status,
                                  boolean official,
                                  boolean closed,
                                  @Nullable String closedReason,
                                  @Nullable TopicTeamRole role,
                                  Set<TopicAction> actions,
                                  boolean frozen,
                                  PlayableItem playable,
                                  QuestionCountItem questions,
                                  int moderationTodo,
                                  List<TeamMemberItem> members,
                                  List<TierItem> tiers) {

    public static WorkshopTopicScreen of(WorkshopTopic workshop, List<TeamMemberItem> members) {
        Topic topic = workshop.topic();
        return new WorkshopTopicScreen(
                topic.topicId().value(),
                topic.names(),
                topic.descriptions(),
                topic.category(),
                urlOf(topic.bannerUrl()),
                urlOf(topic.pictogramUrl()),
                topic.titles(),
                topic.status(),
                topic.official(),
                topic.closed(),
                noteOf(topic.closedReason()),
                workshop.role(),
                workshop.actions(),
                workshop.frozen(),
                new PlayableItem(workshop.playableQuestions(), PlayableQuestions.MINIMUM),
                QuestionCountItem.of(workshop),
                workshop.todo(),
                members,
                Arrays.stream(MasteryTier.values()).map(tier -> new TierItem(tier, tier.xpThreshold())).toList());
    }

    /** Un palier de maîtrise et l'XP du sujet qui l'atteint. */
    public record TierItem(MasteryTier tier, int xpThreshold) {
    }

    /** Questions jouables et le minimum pour publier. */
    public record PlayableItem(int count, int minimum) {
    }

    private static @Nullable String urlOf(@Nullable MediaUrl url) {
        if (url == null) {
            return null;
        }
        return url.value();
    }

    private static @Nullable String noteOf(@Nullable ModerationNote note) {
        if (note == null) {
            return null;
        }
        return note.value();
    }
}
