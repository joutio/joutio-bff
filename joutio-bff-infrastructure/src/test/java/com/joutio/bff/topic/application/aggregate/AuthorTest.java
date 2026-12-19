package com.joutio.bff.topic.application.aggregate;

import com.joutio.bff.account.TestSessions;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.topic.domain.command.AuthorCommand.CreateTopicCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.EditTopicCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.PublishTopicCommand;
import com.joutio.bff.topic.domain.command.AuthorCommand.ReturnQuestionCommand;
import com.joutio.bff.topic.domain.model.CreationLimits;
import com.joutio.bff.topic.domain.model.TopicPlan;
import com.joutio.bff.topic.domain.model.TopicQuestions;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.model.TopicCategory;
import com.joutio.theme.domain.model.TopicDescriptions;
import com.joutio.theme.domain.model.TopicNames;
import com.joutio.theme.domain.model.TopicStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/** Plafonds du plan du créateur : sujets publiés, questions par sujet, gel après expiration du Premium ; le staff signe. */
class AuthorTest {

    private static final String CREATOR = "creator";
    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    private static final CreationLimits LIMITS = new CreationLimits(1, 10, 30, 150);
    private static final SessionPlayer PLAYER = TestSessions.player("u1");

    @Test
    void a_free_creator_can_publish_a_first_topic() {
        assertThatCode(() -> author(false, plan(TopicStatus.DRAFT, false, 0), questions(30, QuestionStatus.APPROVED)).handle(publish()))
                .doesNotThrowAnyException();
    }

    @Test
    void a_free_creator_cannot_publish_a_second_topic() {
        assertThatThrownBy(() -> author(false, plan(TopicStatus.DRAFT, false, 1), TopicQuestions.none()).handle(publish()))
                .is(problem(BffError.TOPIC_QUOTA_EXCEEDED));
    }

    @Test
    void republishing_does_not_count_the_topic_itself() {
        assertThatCode(() -> author(false, plan(TopicStatus.PUBLISHED, false, 1), TopicQuestions.none()).handle(publish()))
                .doesNotThrowAnyException();
    }

    @Test
    void a_premium_creator_can_publish_up_to_ten() {
        assertThatCode(() -> author(false, plan(TopicStatus.DRAFT, true, 9), TopicQuestions.none()).handle(publish()))
                .doesNotThrowAnyException();
    }

    @Test
    void a_free_creator_cannot_publish_an_oversized_topic() {
        assertThatThrownBy(() -> author(false, plan(TopicStatus.DRAFT, false, 0), questions(31, QuestionStatus.PENDING)).handle(publish()))
                .is(problem(BffError.QUESTION_QUOTA_EXCEEDED));
    }

    @Test
    void the_question_quota_ignores_archived_and_rejected() {
        List<QuestionStatus> statuses = new ArrayList<>(Collections.nCopies(29, QuestionStatus.APPROVED));
        statuses.addAll(Collections.nCopies(5, QuestionStatus.ARCHIVED));
        statuses.addAll(Collections.nCopies(5, QuestionStatus.REJECTED));

        assertThatCode(() -> author(false, plan(TopicStatus.PUBLISHED, false, 1), new TopicQuestions(statuses)).handle(returning()))
                .doesNotThrowAnyException();
    }

    @Test
    void a_free_creator_topic_is_full_at_thirty() {
        List<QuestionStatus> statuses = new ArrayList<>(Collections.nCopies(20, QuestionStatus.APPROVED));
        statuses.addAll(Collections.nCopies(9, QuestionStatus.PENDING));
        statuses.add(QuestionStatus.SUSPENDED);

        assertThatThrownBy(() -> author(false, plan(TopicStatus.DRAFT, false, 0), new TopicQuestions(statuses)).handle(returning()))
                .is(problem(BffError.QUESTION_QUOTA_EXCEEDED));
    }

    @Test
    void a_premium_creator_topic_accepts_up_to_hundred_fifty() {
        assertThatCode(() -> author(false, plan(TopicStatus.PUBLISHED, true, 1), questions(149, QuestionStatus.APPROVED)).handle(returning()))
                .doesNotThrowAnyException();
    }

    @Test
    void an_expired_creator_over_the_free_limit_has_frozen_published_topics() {
        Optional<TopicPlan> frozen = plan(TopicStatus.PUBLISHED, false, 2);

        assertThatThrownBy(() -> author(false, frozen, TopicQuestions.none()).handle(editTopic())).is(problem(BffError.TOPIC_OVER_QUOTA));
        assertThatThrownBy(() -> author(false, frozen, TopicQuestions.none()).handle(returning()))
                .is(problem(BffError.TOPIC_OVER_QUOTA));
    }

    @Test
    void an_expired_creator_keeps_drafts_editable() {
        assertThatCode(() -> author(false, plan(TopicStatus.DRAFT, false, 2), TopicQuestions.none()).handle(editTopic())).doesNotThrowAnyException();
    }

    @Test
    void a_free_creator_within_the_limit_can_edit() {
        assertThatCode(() -> author(false, plan(TopicStatus.PUBLISHED, false, 1), TopicQuestions.none()).handle(editTopic())).doesNotThrowAnyException();
    }

    @Test
    void a_premium_creator_is_never_frozen() {
        assertThatCode(() -> author(false, plan(TopicStatus.PUBLISHED, true, 2), TopicQuestions.none()).handle(editTopic())).doesNotThrowAnyException();
    }

    @Test
    void system_topics_are_exempt() {
        Optional<TopicPlan> seed = Optional.of(new TopicPlan(
                new TopicIdentifier("seed"),
                new PlayerIdentifier(JoutioConstants.SYSTEM_USER_ID),
                TopicStatus.PUBLISHED,
                false,
                0));

        assertThatCode(() -> author(false, seed, questions(500, QuestionStatus.APPROVED)).handle(returning())).doesNotThrowAnyException();
        assertThatCode(() -> author(false, seed, TopicQuestions.none()).handle(editTopic())).doesNotThrowAnyException();
    }

    @Test
    void an_unknown_topic_is_exempt() {
        assertThatCode(() -> author(false, Optional.empty(), TopicQuestions.none()).handle(editTopic())).doesNotThrowAnyException();
    }

    @Test
    void staff_is_bound_by_no_limit_and_signs_as_staff() {
        Requester requester = author(true, plan(TopicStatus.PUBLISHED, false, 2), TopicQuestions.none()).handle(editTopic());

        assertThat(requester).isEqualTo(Requester.staff(new PlayerIdentifier("u1")));
        assertThatCode(() -> author(true, plan(TopicStatus.DRAFT, false, 5), questions(400, QuestionStatus.APPROVED)).handle(publish()))
                .doesNotThrowAnyException();
    }

    @Test
    void a_player_signs_with_their_premium() {
        assertThat(Author.restore(new UserIdentifier("u1"), true, false, LIMITS, Optional.empty(), TopicQuestions.none())
                .requester()).isEqualTo(Requester.player(new PlayerIdentifier("u1"), true));
    }

    @Test
    void only_staff_creates_official_topics() {
        CreateTopicCommand command = new CreateTopicCommand(
                PLAYER,
                mock(TopicNames.class),
                mock(TopicDescriptions.class),
                TopicCategory.values()[0],
                null,
                NOW);

        TopicCommand.CreateTopicCommand player = author(false, Optional.empty(), TopicQuestions.none()).handle(command);
        TopicCommand.CreateTopicCommand official = author(true, Optional.empty(), TopicQuestions.none()).handle(command);

        assertThat(player.official()).isFalse();
        assertThat(official.official()).isTrue();
        assertThat(player.createdAt()).isEqualTo(NOW);
    }

    /** Un auteur gratuit (ou du staff) chargé avec le plan du sujet visé et ses questions. */
    private static Author author(boolean staff, Optional<TopicPlan> plan, TopicQuestions questions) {
        return Author.restore(new UserIdentifier("u1"), false, staff, LIMITS, plan, questions);
    }

    private static PublishTopicCommand publish() {
        return new PublishTopicCommand(PLAYER, new TopicIdentifier("t1"));
    }

    private static EditTopicCommand editTopic() {
        return new EditTopicCommand(PLAYER, new TopicIdentifier("t1"));
    }

    private static ReturnQuestionCommand returning() {
        return new ReturnQuestionCommand(PLAYER, new QuestionIdentifier("q1"));
    }

    private static Optional<TopicPlan> plan(TopicStatus status, boolean creatorPremium, long published) {
        return Optional.of(new TopicPlan(
                new TopicIdentifier("t1"),
                new PlayerIdentifier(CREATOR),
                status,
                creatorPremium,
                published));
    }

    private static TopicQuestions questions(int count, QuestionStatus status) {
        return new TopicQuestions(Collections.nCopies(count, status));
    }
}
