package com.joutio.bff.topic.application.aggregate;

import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.session.TestSessions;
import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.bff.topic.domain.command.CreateTopicCommand;
import com.joutio.bff.topic.domain.model.AuthorSnapshot;
import com.joutio.bff.topic.domain.model.CreationLimits;
import com.joutio.bff.topic.domain.model.TopicPlan;
import com.joutio.bff.topic.domain.model.TopicQuestions;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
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
class AuthorAggregateTest {

    private static final String CREATOR = "creator";
    private static final CreationLimits LIMITS = new CreationLimits(1, 10, 30, 150);
    private static final AuthorAggregate AUTHOR = author(false, false);

    @Test
    void a_free_creator_can_publish_a_first_topic() {
        assertThatCode(() -> AUTHOR.publish(plan(TopicStatus.DRAFT, false, 0), questions(30, QuestionStatus.APPROVED)))
                .doesNotThrowAnyException();
    }

    @Test
    void a_free_creator_cannot_publish_a_second_topic() {
        assertThatThrownBy(() -> AUTHOR.publish(plan(TopicStatus.DRAFT, false, 1), TopicQuestions.none()))
                .is(problem(BffError.TOPIC_QUOTA_EXCEEDED));
    }

    @Test
    void republishing_does_not_count_the_topic_itself() {
        assertThatCode(() -> AUTHOR.publish(plan(TopicStatus.PUBLISHED, false, 1), TopicQuestions.none()))
                .doesNotThrowAnyException();
    }

    @Test
    void a_premium_creator_can_publish_up_to_ten() {
        assertThatCode(() -> AUTHOR.publish(plan(TopicStatus.DRAFT, true, 9), TopicQuestions.none()))
                .doesNotThrowAnyException();
    }

    @Test
    void a_free_creator_cannot_publish_an_oversized_topic() {
        assertThatThrownBy(() -> AUTHOR.publish(plan(TopicStatus.DRAFT, false, 0), questions(31, QuestionStatus.PENDING)))
                .is(problem(BffError.QUESTION_QUOTA_EXCEEDED));
    }

    @Test
    void the_question_quota_ignores_archived_and_rejected() {
        List<QuestionStatus> statuses = new ArrayList<>(Collections.nCopies(29, QuestionStatus.APPROVED));
        statuses.addAll(Collections.nCopies(5, QuestionStatus.ARCHIVED));
        statuses.addAll(Collections.nCopies(5, QuestionStatus.REJECTED));

        assertThatCode(() -> AUTHOR.returnQuestion(plan(TopicStatus.PUBLISHED, false, 1), new TopicQuestions(statuses)))
                .doesNotThrowAnyException();
    }

    @Test
    void a_free_creator_topic_is_full_at_thirty() {
        List<QuestionStatus> statuses = new ArrayList<>(Collections.nCopies(20, QuestionStatus.APPROVED));
        statuses.addAll(Collections.nCopies(9, QuestionStatus.PENDING));
        statuses.add(QuestionStatus.SUSPENDED);

        assertThatThrownBy(() -> AUTHOR.returnQuestion(plan(TopicStatus.DRAFT, false, 0), new TopicQuestions(statuses)))
                .is(problem(BffError.QUESTION_QUOTA_EXCEEDED));
    }

    @Test
    void a_premium_creator_topic_accepts_up_to_hundred_fifty() {
        assertThatCode(() -> AUTHOR.returnQuestion(plan(TopicStatus.PUBLISHED, true, 1), questions(149, QuestionStatus.APPROVED)))
                .doesNotThrowAnyException();
    }

    @Test
    void an_expired_creator_over_the_free_limit_has_frozen_published_topics() {
        Optional<TopicPlan> frozen = plan(TopicStatus.PUBLISHED, false, 2);

        assertThatThrownBy(() -> AUTHOR.edit(frozen)).is(problem(BffError.TOPIC_OVER_QUOTA));
        assertThatThrownBy(() -> AUTHOR.returnQuestion(frozen, TopicQuestions.none()))
                .is(problem(BffError.TOPIC_OVER_QUOTA));
    }

    @Test
    void an_expired_creator_keeps_drafts_editable() {
        assertThatCode(() -> AUTHOR.edit(plan(TopicStatus.DRAFT, false, 2))).doesNotThrowAnyException();
    }

    @Test
    void a_free_creator_within_the_limit_can_edit() {
        assertThatCode(() -> AUTHOR.edit(plan(TopicStatus.PUBLISHED, false, 1))).doesNotThrowAnyException();
    }

    @Test
    void a_premium_creator_is_never_frozen() {
        assertThatCode(() -> AUTHOR.edit(plan(TopicStatus.PUBLISHED, true, 2))).doesNotThrowAnyException();
    }

    @Test
    void system_topics_are_exempt() {
        Optional<TopicPlan> seed = Optional.of(new TopicPlan(
                new TopicIdentifier("seed"),
                new PlayerIdentifier(JoutioConstants.SYSTEM_USER_ID),
                TopicStatus.PUBLISHED,
                false,
                0));

        assertThatCode(() -> AUTHOR.returnQuestion(seed, questions(500, QuestionStatus.APPROVED))).doesNotThrowAnyException();
        assertThatCode(() -> AUTHOR.edit(seed)).doesNotThrowAnyException();
    }

    @Test
    void an_unknown_topic_is_exempt() {
        assertThatCode(() -> AUTHOR.edit(Optional.empty())).doesNotThrowAnyException();
    }

    @Test
    void staff_is_bound_by_no_limit_and_signs_as_staff() {
        AuthorAggregate staff = author(false, true);

        Requester requester = staff.edit(plan(TopicStatus.PUBLISHED, false, 2));

        assertThat(requester).isEqualTo(Requester.staff(new PlayerIdentifier("u1")));
        assertThatCode(() -> staff.publish(plan(TopicStatus.DRAFT, false, 5), questions(400, QuestionStatus.APPROVED)))
                .doesNotThrowAnyException();
    }

    @Test
    void a_player_signs_with_their_premium() {
        assertThat(author(true, false).requester()).isEqualTo(Requester.player(new PlayerIdentifier("u1"), true));
    }

    @Test
    void only_staff_creates_official_topics() {
        CreateTopicCommand command = new CreateTopicCommand(
                TestSessions.player("u1"),
                mock(TopicNames.class),
                mock(TopicDescriptions.class),
                TopicCategory.values()[0],
                null);

        TopicCommand.CreateTopicCommand player = AUTHOR.proposeTopic(command, Instant.EPOCH);
        TopicCommand.CreateTopicCommand official = author(false, true).proposeTopic(command, Instant.EPOCH);

        assertThat(player.official()).isFalse();
        assertThat(official.official()).isTrue();
    }

    private static AuthorAggregate author(boolean premium, boolean staff) {
        return AuthorAggregate.from(new AuthorSnapshot(new UserIdentifier("u1"), premium, staff, LIMITS));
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
