package com.joutio.bff.topic.application.service;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.topic.FakeAuthorPort;
import com.joutio.bff.topic.domain.command.AuthorCommand.EditQuestionCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.EditTopicCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.PublishTopicCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.ReturnQuestionCommand;
import com.joutio.bff.topic.domain.model.ReadRequesterQuery;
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

/** L'auteur chargé pour chaque commande la juge et rend le demandeur signé ; ses refus atteignent l'appelant. */
class AuthorServiceTest {

    private static final TopicIdentifier TOPIC = new TopicIdentifier("t1");
    private static final QuestionIdentifier QUESTION = new QuestionIdentifier("q1");

    private final FakeAuthorPort authors = new FakeAuthorPort();
    private final AuthorService service = new AuthorService(authors);

    @Test
    void an_edit_returns_the_signed_requester() {
        authors.plan = plan(TopicStatus.PUBLISHED, 1);

        Requester requester = service.edit(new EditTopicCommand(TestSessions.premium("u1"), TOPIC)).join();

        assertThat(requester).isEqualTo(Requester.player(new PlayerIdentifier("u1"), true));
    }

    @Test
    void a_frozen_topic_refuses_the_edit_of_its_questions() {
        authors.plan = plan(TopicStatus.PUBLISHED, 2);

        assertThatThrownBy(() -> service.edit(new EditQuestionCommand(TestSessions.player("u1"), QUESTION)).join())
                .isInstanceOf(CompletionException.class)
                .cause().is(problem(BffError.TOPIC_OVER_QUOTA));
    }

    @Test
    void a_full_topic_refuses_a_returning_question() {
        authors.plan = plan(TopicStatus.DRAFT, 0);
        authors.questions.addAll(Collections.nCopies(30, QuestionStatus.APPROVED));

        assertThatThrownBy(() -> service.returnQuestion(new ReturnQuestionCommand(TestSessions.player("u1"), QUESTION)).join())
                .isInstanceOf(CompletionException.class)
                .cause().is(problem(BffError.QUESTION_QUOTA_EXCEEDED));
    }

    @Test
    void an_oversized_topic_cannot_be_published() {
        authors.plan = plan(TopicStatus.DRAFT, 0);
        authors.questions.addAll(Collections.nCopies(31, QuestionStatus.APPROVED));

        assertThatThrownBy(() -> service.publish(new PublishTopicCommand(TestSessions.player("u1"), TOPIC)).join())
                .isInstanceOf(CompletionException.class)
                .cause().is(problem(BffError.QUESTION_QUOTA_EXCEEDED));
    }

    @Test
    void staff_returns_a_question_to_a_full_topic() {
        authors.plan = plan(TopicStatus.PUBLISHED, 5);
        authors.questions.addAll(Collections.nCopies(30, QuestionStatus.APPROVED));

        Requester requester = service.returnQuestion(new ReturnQuestionCommand(TestSessions.admin("admin-1"), QUESTION)).join();

        assertThat(requester).isEqualTo(Requester.staff(new PlayerIdentifier("admin-1")));
    }

    @Test
    void the_requester_is_signed_with_the_premium_of_the_session() {
        Requester requester = service.requester(new ReadRequesterQuery(TestSessions.premium("u1"))).join();

        assertThat(requester).isEqualTo(Requester.player(new PlayerIdentifier("u1"), true));
    }

    private static Optional<TopicPlan> plan(TopicStatus status, long published) {
        return Optional.of(new TopicPlan(TOPIC, new PlayerIdentifier("creator"), status, false, published));
    }
}
