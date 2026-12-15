package com.joutio.bff.application.policy;

import com.joutio.bff.application.config.CreationLimitsProperties;

import com.joutio.bff.domain.exception.BffError;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.Question;
import com.joutio.theme.domain.query.QuestionQuery;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static com.joutio.bff.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Plafonds du plan : sujets publiés par créateur, questions par sujet, gel après expiration du Premium. */
@SuppressWarnings("unchecked")
class TopicCreationLimitPolicyTest {

    private static final String CREATOR = "creator";

    private final QueryGateway queries = mock(QueryGateway.class);
    private final PremiumAccessPolicy premium = mock(PremiumAccessPolicy.class);
    private final TopicCreationLimitPolicy policy = new TopicCreationLimitPolicy(
            queries, premium, new CreationLimitsProperties(1, 10, 30, 150));

    @Test
    void freeCreatorCanPublishFirstTopic() {
        stub(false, topic("t1", CREATOR, TopicStatus.DRAFT), 0, questions(30, QuestionStatus.APPROVED));
        assertThatCode(() -> policy.ensureCanPublish("t1").join()).doesNotThrowAnyException();
    }

    @Test
    void freeCreatorCannotPublishSecondTopic() {
        stub(false, topic("t2", CREATOR, TopicStatus.DRAFT), 1, List.of());
        assertThatThrownBy(() -> policy.ensureCanPublish("t2").join())
                .cause().is(problem(BffError.TOPIC_QUOTA_EXCEEDED));
    }

    @Test
    void premiumCreatorCanPublishUpToTen() {
        stub(true, topic("t10", CREATOR, TopicStatus.DRAFT), 9, List.of());
        assertThatCode(() -> policy.ensureCanPublish("t10").join()).doesNotThrowAnyException();
    }

    @Test
    void freeCreatorCannotPublishOversizedTopic() {
        stub(false, topic("t1", CREATOR, TopicStatus.DRAFT), 0, questions(31, QuestionStatus.PENDING));
        assertThatThrownBy(() -> policy.ensureCanPublish("t1").join())
                .cause().is(problem(BffError.QUESTION_QUOTA_EXCEEDED));
    }

    @Test
    void questionQuotaIgnoresArchivedAndRejected() {
        List<Question> list = new ArrayList<>(questions(29, QuestionStatus.APPROVED));
        list.addAll(questions(5, QuestionStatus.ARCHIVED));
        list.addAll(questions(5, QuestionStatus.REJECTED));
        stub(false, topic("t1", CREATOR, TopicStatus.PUBLISHED), 1, list);
        assertThatCode(() -> policy.ensureCanAddQuestion("t1").join()).doesNotThrowAnyException();
    }

    @Test
    void freeCreatorTopicIsFullAtThirty() {
        List<Question> list = new ArrayList<>(questions(20, QuestionStatus.APPROVED));
        list.addAll(questions(9, QuestionStatus.PENDING));
        list.addAll(questions(1, QuestionStatus.SUSPENDED));
        stub(false, topic("t1", CREATOR, TopicStatus.DRAFT), 0, list);
        assertThatThrownBy(() -> policy.ensureCanAddQuestion("t1").join())
                .cause().is(problem(BffError.QUESTION_QUOTA_EXCEEDED));
    }

    @Test
    void premiumCreatorTopicAcceptsUpToHundredFifty() {
        stub(true, topic("t1", CREATOR, TopicStatus.PUBLISHED), 1, questions(149, QuestionStatus.APPROVED));
        assertThatCode(() -> policy.ensureCanAddQuestion("t1").join()).doesNotThrowAnyException();
    }

    @Test
    void expiredCreatorOverFreeLimitHasFrozenPublishedTopics() {
        stub(false, topic("t1", CREATOR, TopicStatus.PUBLISHED), 2, List.of());
        assertThatThrownBy(() -> policy.ensureEditable("t1").join())
                .cause().is(problem(BffError.TOPIC_OVER_QUOTA));
        assertThatThrownBy(() -> policy.ensureCanAddQuestion("t1").join())
                .cause().is(problem(BffError.TOPIC_OVER_QUOTA));
    }

    @Test
    void expiredCreatorKeepsDraftsEditable() {
        stub(false, topic("d1", CREATOR, TopicStatus.DRAFT), 2, List.of());
        assertThatCode(() -> policy.ensureEditable("d1").join()).doesNotThrowAnyException();
    }

    @Test
    void freeCreatorWithinLimitCanEdit() {
        stub(false, topic("t1", CREATOR, TopicStatus.PUBLISHED), 1, List.of());
        assertThatCode(() -> policy.ensureEditable("t1").join()).doesNotThrowAnyException();
    }

    @Test
    void premiumCreatorIsNeverFrozen() {
        stub(true, topic("t1", CREATOR, TopicStatus.PUBLISHED), 2, List.of());
        assertThatCode(() -> policy.ensureEditable("t1").join()).doesNotThrowAnyException();
    }

    @Test
    void systemTopicsAreExempt() {
        stub(false, topic("seed", JoutioConstants.SYSTEM_USER_ID, TopicStatus.PUBLISHED), 0,
                questions(500, QuestionStatus.APPROVED));
        assertThatCode(() -> policy.ensureCanAddQuestion("seed").join()).doesNotThrowAnyException();
        assertThatCode(() -> policy.ensureEditable("seed").join()).doesNotThrowAnyException();
    }

    @Test
    void unknownTopicIsExempt() {
        stub(false, null, 5, List.of());
        assertThatCode(() -> policy.ensureEditable("ghost").join()).doesNotThrowAnyException();
    }

    private void stub(boolean creatorPremium, Topic topic, long published, List<Question> questions) {
        when(premium.premium(any())).thenReturn(CompletableFuture.completedFuture(creatorPremium));
        when(queries.query(any(TopicQuery.GetTopicQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(topic));
        SearchResponse<Topic> page = new SearchResponse<>(List.of(), 0, 1, published, (int) published, List.of(),
                true, true, published == 0);
        when(queries.query(any(TopicQuery.SearchTopicsQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(page));
        when(queries.query(any(QuestionQuery.GetQuestionsByTopicQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(questions));
    }

    private static Topic topic(String id, String creator, TopicStatus status) {
        Topic topic = mock(Topic.class);
        when(topic.topicId()).thenReturn(new TopicIdentifier(id));
        when(topic.creatorId()).thenReturn(new PlayerIdentifier(creator));
        when(topic.status()).thenReturn(status);
        return topic;
    }

    private static List<Question> questions(int count, QuestionStatus status) {
        Question question = mock(Question.class);
        when(question.status()).thenReturn(status);
        List<Question> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(question);
        }
        return list;
    }
}
