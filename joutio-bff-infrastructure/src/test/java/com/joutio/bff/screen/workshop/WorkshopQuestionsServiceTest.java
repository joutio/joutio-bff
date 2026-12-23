package com.joutio.bff.screen.workshop;

import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.microservice.core.domain.model.search.FilterOperator;
import com.joutio.microservice.core.domain.model.search.SortDirection;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.model.QuestionStatus;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.TopicModeration;
import com.joutio.theme.domain.query.WorkshopTopic;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Set;

import static com.joutio.bff.screen.ScreenFixtures.ME;
import static com.joutio.bff.screen.ScreenFixtures.page;
import static com.joutio.bff.screen.ScreenFixtures.topic;
import static com.joutio.bff.screen.workshop.WorkshopFixtures.TOPIC;
import static com.joutio.bff.screen.workshop.WorkshopFixtures.french;
import static com.joutio.bff.screen.workshop.WorkshopFixtures.question;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Questions : les paramètres de l'écran deviennent la recherche de theme ; une ligne par question vue. */
class WorkshopQuestionsServiceTest {

    private final TopicReads topics = mock(TopicReads.class);
    private final PlayerReads players = mock(PlayerReads.class);
    private final WorkshopQuestionsService service = new WorkshopQuestionsService(topics, players);

    @BeforeEach
    void reads() {
        when(players.settings(ME)).thenReturn(completedFuture(PlayerSettings.defaults(new PlayerIdentifier("me"))));
        when(topics.workshopTopic("t1", ME)).thenReturn(completedFuture(new WorkshopTopic(
                topic("t1", TopicStatus.DRAFT, "Rome", "me"), null, Set.of(), false, 0, 1, 30,
                TopicModeration.empty(TOPIC))));
        when(topics.editorQuestions(eq("t1"), eq(ME), any())).thenReturn(completedFuture(page(1, List.of(
                question("q1", "me", QuestionStatus.PENDING, french("Capitale ?", "Paris"))))));
    }

    @Test
    void without_a_status_the_archived_questions_are_hidden_and_the_newest_come_first() {
        WorkshopQuestionsScreen screen = service.questions(ME, "t1",
                new WorkshopQuestionsScreenRequest(null, null, null, null, null, null)).join();

        SearchRequest sent = sent();
        assertThat(sent.filters()).containsExactly(
                new FilterRequest("status", FilterOperator.NOT_EQUALS, "ARCHIVED", null, null));
        assertThat(sent.sorts()).containsExactly(new SortRequest("createdAt", SortDirection.DESC));
        assertThat(screen.questions()).isEqualTo(new QuestionCountItem(1, 30));
        assertThat(screen.page().content()).singleElement().satisfies(row -> {
            assertThat(row.text()).isEqualTo("Capitale ?");
            assertThat(row.mine()).isTrue();
            assertThat(row.translated()).isFalse();
        });
    }

    @Test
    void the_filters_the_text_and_the_sort_reach_theme() {
        service.questions(ME, "t1", new WorkshopQuestionsScreenRequest("rome", QuestionStatus.REJECTED, true,
                WorkshopQuestionSort.MOST_REPORTED, 2, 10)).join();

        SearchRequest sent = sent();
        assertThat(sent.query()).isEqualTo("rome");
        assertThat(sent.filters()).containsExactly(
                new FilterRequest("status", FilterOperator.EQUALS, "REJECTED", null, null),
                new FilterRequest("translated", FilterOperator.EQUALS, true, null, null));
        assertThat(sent.sorts()).containsExactly(new SortRequest("openReports", SortDirection.DESC));
        assertThat(sent.page().number()).isEqualTo(2);
    }

    private SearchRequest sent() {
        ArgumentCaptor<SearchRequest> request = ArgumentCaptor.forClass(SearchRequest.class);
        verify(topics).editorQuestions(eq("t1"), eq(ME), request.capture());
        return request.getValue();
    }
}
