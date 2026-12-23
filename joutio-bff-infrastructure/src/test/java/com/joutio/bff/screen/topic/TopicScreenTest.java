package com.joutio.bff.screen.topic;

import com.joutio.bff.screen.shared.LeaderboardRowItem;
import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.model.EquippedTitle;
import com.joutio.player.domain.model.TitleTier;
import com.joutio.player.domain.query.PlayerTopicFollow;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.model.TopicTeamRole;
import com.joutio.theme.domain.model.TopicTierTitles;
import com.joutio.theme.domain.model.TopicTitle;
import com.joutio.theme.domain.model.TopicTitleTier;
import com.joutio.theme.domain.model.TopicTitles;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicPopularity;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.joutio.bff.screen.ScreenFixtures.NOW;
import static com.joutio.bff.screen.ScreenFixtures.title;
import static com.joutio.bff.screen.ScreenFixtures.topic;
import static com.joutio.bff.screen.ScreenFixtures.topicProgress;
import static org.assertj.core.api.Assertions.assertThat;

/** La fiche d'un sujet assemblée : compteurs, suivi, rôle, maîtrise et les sept titres du sujet. */
class TopicScreenTest {

    private static final Topic ROME = topic("t1", TopicStatus.PUBLISHED, "Antiquité romaine", "me").toBuilder()
            .titles(TopicTitles.NONE.with(Language.FR,
                    new TopicTierTitles(Map.of(TopicTitleTier.OR, new TopicTitle("Centurion")))))
            .build();

    @Test
    void the_sheet_shows_the_topic_for_its_reader() {
        LeaderboardRowItem me = new LeaderboardRowItem(14, new PlayerCard("me", "Moi", null, false, false), 1600);

        TopicScreen screen = TopicScreen.of(new TopicScreen.Parts(
                "me",
                Language.EN,
                ROME,
                new TopicPopularity(new TopicIdentifier("t1"), 42, 120, 80, NOW, 3),
                new PlayerTopicFollow(new com.joutio.player.domain.identifier.PlayerIdentifier("me"),
                        new com.joutio.player.domain.identifier.TopicIdentifier("t1"), true, NOW, 0),
                topicProgress("me", "t1", 1600, 12),
                35,
                List.of(title("me", "t1", MasteryTier.FER), title("me", "t1", MasteryTier.BRONZE),
                        title("me", "t1", MasteryTier.ARGENT)),
                new EquippedTitle(new com.joutio.player.domain.identifier.TopicIdentifier("t1"),
                        new TitleTier("BRONZE")),
                List.of(),
                me,
                List.of()));

        assertThat(screen.name()).isEqualTo("Antiquité romaine");
        assertThat(screen.followers()).isEqualTo(42);
        assertThat(screen.questions()).isEqualTo(80);
        assertThat(screen.following()).isTrue();
        assertThat(screen.role()).isEqualTo(TopicTeamRole.CREATOR);
        assertThat(screen.mastery().tier()).isEqualTo(MasteryTier.ARGENT);
        assertThat(screen.playedQuestions()).isEqualTo(35);
        assertThat(screen.me()).isEqualTo(me);
        assertThat(screen.titles()).extracting(TopicTitleItem::tier).containsExactly(MasteryTier.values());
        assertThat(screen.titles().get(1)).isEqualTo(new TopicTitleItem(MasteryTier.BRONZE, null, 500, NOW, true));
        assertThat(screen.titles().get(3)).isEqualTo(new TopicTitleItem(MasteryTier.OR, "Centurion", 4_000, null,
                false));
    }

    @Test
    void a_topic_never_counted_nor_followed_shows_zeros() {
        TopicScreen screen = TopicScreen.of(new TopicScreen.Parts("ada", Language.FR, ROME, null, null,
                topicProgress("ada", "t1", 0, 0), 0, List.of(), null, List.of(), null, List.of()));

        assertThat(screen.followers()).isZero();
        assertThat(screen.following()).isFalse();
        assertThat(screen.role()).isNull();
        assertThat(screen.titles()).allMatch(item -> item.unlockedAt() == null && !item.worn());
    }
}
