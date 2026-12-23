package com.joutio.bff.screen.shared;

import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.model.TopicCategory;
import org.junit.jupiter.api.Test;

import static com.joutio.bff.screen.ScreenFixtures.card;
import static org.assertj.core.api.Assertions.assertThat;

class TopicItemTest {

    @Test
    void the_name_is_in_the_language_of_the_player() {
        assertThat(TopicItem.of(card("t1", TopicCategory.HISTORY, "Histoire", "History"), Language.EN).name())
                .isEqualTo("History");
    }

    @Test
    void without_a_name_in_that_language_the_french_one_is_shown() {
        assertThat(TopicItem.of(card("t1", TopicCategory.HISTORY, "Histoire", null), Language.EN).name())
                .isEqualTo("Histoire");
    }
}
