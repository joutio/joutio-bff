package com.joutio.bff.screen.shared;

import com.joutio.game.domain.model.RoundStatus;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.junit.jupiter.api.Test;

import static com.joutio.bff.screen.GameFixtures.round;
import static org.assertj.core.api.Assertions.assertThat;

/** Une question se montre dans la langue du joueur, à défaut en français. */
class QuestionViewTest {

    @Test
    void a_question_without_the_reader_language_is_shown_in_french() {
        QuestionView question = QuestionView.of(round(3, RoundStatus.QUESTION_SHOWN), Language.EN);

        assertThat(question.questionId()).isEqualTo("q3");
        assertThat(question.text()).isEqualTo("Question 3");
        assertThat(question.answers()).hasSize(4);
    }
}
