package com.joutio.bff.admin.question;

import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.model.TopicName;
import com.joutio.theme.domain.model.TopicNames;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.StaffTopicOption;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static com.joutio.bff.screen.ScreenFixtures.page;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les questions dans la console : filtres traduits en recherche de theme, nom français du sujet sur chaque ligne. */
class AdminQuestionServiceTest {

    private final TopicReads topics = mock(TopicReads.class);
    private final PlayerReads players = mock(PlayerReads.class);
    private final AdminQuestionService service = new AdminQuestionService(topics, players);

    @BeforeEach
    void setUp() {
        StaffTopicOption history = new StaffTopicOption(new TopicIdentifier("history"),
                new TopicNames(Map.of(Language.FR, new TopicName("Histoire"))), TopicStatus.PUBLISHED, 12, true, false);
        when(topics.staffTopics()).thenReturn(completedFuture(List.of(history)));
    }

    @Test
    void each_question_carries_the_french_name_of_its_topic_or_none_once_deleted() {
        EditorQuestion known = question("history");
        EditorQuestion orphan = question("gone");
        when(topics.staffQuestions(any())).thenReturn(completedFuture(page(2, List.of(known, orphan))));

        SearchResponse<AdminQuestionRow> rows = service
                .questions(new AdminQuestionsScreenRequest("rome", "history", QuestionStatus.APPROVED, null, true,
                        QuestionSort.RECENT_CREATED, null, null))
                .join();

        assertThat(rows.content()).extracting(AdminQuestionRow::topicName).containsExactly("Histoire", null);
        SearchRequest search = searched();
        assertThat(search.query()).isEqualTo("rome");
        assertThat(search.filters()).extracting(FilterRequest::property)
                .containsExactly("topicId", "status", "totalReports");
        assertThat(search.sorts().getFirst().property()).isEqualTo("createdAt");
    }

    @Test
    void the_report_queue_keeps_open_reports_and_orders_by_the_last_one() {
        when(topics.staffQuestions(any())).thenReturn(completedFuture(page(0, List.of())));

        service.reports(new AdminQuestionReportsScreenRequest(null, null, true, null, null, null)).join();

        SearchRequest search = searched();
        assertThat(search.filters()).extracting(FilterRequest::property).containsExactly("openReports", "status");
        assertThat(search.filters().get(1).value()).isEqualTo(QuestionStatus.SUSPENDED.name());
        assertThat(search.sorts().getFirst().property()).isEqualTo("lastReportedAt");
    }

    private SearchRequest searched() {
        ArgumentCaptor<SearchRequest> search = ArgumentCaptor.forClass(SearchRequest.class);
        verify(topics).staffQuestions(search.capture());
        return search.getValue();
    }

    private static EditorQuestion question(String topicId) {
        EditorQuestion question = mock(EditorQuestion.class);
        when(question.topicId()).thenReturn(new TopicIdentifier(topicId));
        return question;
    }
}
