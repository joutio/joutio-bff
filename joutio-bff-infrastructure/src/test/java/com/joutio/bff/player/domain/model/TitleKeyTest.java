package com.joutio.bff.player.domain.model;

import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.progression.domain.identifier.TopicIdentifier;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.progression.domain.model.PlayerTitle;
import org.junit.jupiter.api.Test;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TitleKeyTest {

    @Test
    void a_key_designates_a_progression_title() {
        assertThat(new TitleKey("topic-1:OR").toPlayerTitle())
                .isEqualTo(new PlayerTitle(new TopicIdentifier("topic-1"), MasteryTier.OR));
    }

    @Test
    void a_malformed_key_is_refused() {
        assertThatThrownBy(() -> new TitleKey("topic-1")).is(problem(BffError.INVALID_EQUIPPED_TITLE));
        assertThatThrownBy(() -> new TitleKey("topic-1:LEGEND")).is(problem(BffError.INVALID_EQUIPPED_TITLE));
    }

    @Test
    void an_absent_or_blank_key_is_no_title() {
        assertThat(TitleKey.of(null)).isNull();
        assertThat(TitleKey.of("  ")).isNull();
        assertThat(TitleKey.of("topic-1:OR")).isEqualTo(new TitleKey("topic-1:OR"));
    }
}
