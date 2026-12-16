package com.joutio.bff.topic.application.service;

import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.session.TestSessions;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.topic.FakeAuthorPort;
import com.joutio.bff.topic.domain.model.TopicPlan;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.model.TopicStatus;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Optional;
import java.util.concurrent.CompletionException;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Les plafonds se jugent sur l'auteur et le plan du sujet lus en parallèle ; le demandeur signé est renvoyé. */
class TopicQuotaServiceTest {

    private static final TopicIdentifier TOPIC = new TopicIdentifier("t1");

    private final FakeAuthorPort authors = new FakeAuthorPort();
    private final TopicQuotaService quotas = new TopicQuotaService(authors);
    private final TopicAuthoringService authoring = new TopicAuthoringService(authors);

    @Test
    void an_edit_returns_the_signed_requester_without_reading_questions() {
        authors.plan = plan(TopicStatus.PUBLISHED, 1);

        Requester requester = quotas.ensureTopicEditable(TestSessions.premium("u1"), TOPIC).join();

        assertThat(requester).isEqualTo(Requester.player(new PlayerIdentifier("u1"), true));
        assertThat(authors.questionReads).isZero();
    }

    @Test
    void a_frozen_topic_refuses_the_edit_of_its_questions() {
        authors.plan = plan(TopicStatus.PUBLISHED, 2);

        assertThatThrownBy(() -> quotas.ensureQuestionEditable(TestSessions.player("u1"), new QuestionIdentifier("q1")).join())
                .isInstanceOf(CompletionException.class)
                .cause().is(problem(BffError.TOPIC_OVER_QUOTA));
    }

    @Test
    void a_returning_question_of_an_unknown_question_reads_no_questions() {
        Requester requester = quotas.ensureQuestionCanReturn(TestSessions.player("u1"), new QuestionIdentifier("q1")).join();

        assertThat(requester.staff()).isFalse();
        assertThat(authors.questionReads).isZero();
    }

    @Test
    void a_full_topic_refuses_a_returning_question() {
        authors.plan = plan(TopicStatus.DRAFT, 0);
        authors.questions.addAll(Collections.nCopies(30, QuestionStatus.APPROVED));

        assertThatThrownBy(() -> quotas.ensureQuestionCanReturn(TestSessions.player("u1"), new QuestionIdentifier("q1")).join())
                .isInstanceOf(CompletionException.class)
                .cause().is(problem(BffError.QUESTION_QUOTA_EXCEEDED));
    }

    @Test
    void publishing_reads_the_questions_of_the_topic() {
        authors.plan = plan(TopicStatus.DRAFT, 0);
        authors.questions.addAll(Collections.nCopies(31, QuestionStatus.APPROVED));

        assertThatThrownBy(() -> quotas.ensureCanPublish(TestSessions.player("u1"), TOPIC).join())
                .isInstanceOf(CompletionException.class)
                .cause().is(problem(BffError.QUESTION_QUOTA_EXCEEDED));
    }

    @Test
    void staff_creates_a_question_in_a_full_topic() {
        authors.plan = plan(TopicStatus.PUBLISHED, 5);
        authors.questions.addAll(Collections.nCopies(30, QuestionStatus.APPROVED));

        Requester requester = quotas.ensureQuestionCanReturn(TestSessions.admin("admin-1"), new QuestionIdentifier("q1")).join();

        assertThat(requester).isEqualTo(Requester.staff(new PlayerIdentifier("admin-1")));
        assertThat(authoring).isNotNull();
    }

    private static Optional<TopicPlan> plan(TopicStatus status, long published) {
        return Optional.of(new TopicPlan(TOPIC, new PlayerIdentifier("creator"), status, false, published));
    }
}
