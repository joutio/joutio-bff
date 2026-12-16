package com.joutio.bff.topic.infrastructure.out.theme;

import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.bff.topic.application.port.out.TopicReadPort;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.Question;
import com.joutio.theme.domain.query.QuestionLanguageCoverage;
import com.joutio.theme.domain.query.QuestionQuery;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicCard;
import com.joutio.theme.domain.query.TopicFacetCount;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Sujets et questions par le bus de requêtes de theme. */
@Component
@SecondaryAdapter
public class TopicReadAdapter implements TopicReadPort {

    private final QueryGateway queryGateway;

    public TopicReadAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<Topic> topic(TopicIdentifier topicId) {
        return queryGateway.query(
                new TopicQuery.GetTopicQuery(topicId),
                QueryResponseTypes.instanceOf(Topic.class));
    }

    @Override
    public CompletableFuture<Question> question(QuestionIdentifier questionId) {
        return queryGateway.query(
                new QuestionQuery.GetQuestionQuery(questionId),
                QueryResponseTypes.instanceOf(Question.class));
    }

    @Override
    public CompletableFuture<Long> publishedTopicCount(PlayerIdentifier creatorId) {
        List<FilterRequest> filters = List.of(
                SearchRules.equalTo("creatorId", creatorId.value()),
                SearchRules.equalTo("status", TopicStatus.PUBLISHED.name()));
        SearchRequest request = SearchRules.of(filters, SearchRules.descending("updatedAt"), 0, 1);
        return queryGateway.query(
                        new TopicQuery.SearchTopicsQuery(request),
                        QueryResponseTypes.searchResponseOf(Topic.class))
                .thenApply(page -> page.totalElements());
    }

    @Override
    public CompletableFuture<List<Question>> questionsOf(TopicIdentifier topicId) {
        return queryGateway.query(
                new QuestionQuery.GetQuestionsByTopicQuery(topicId),
                QueryResponseTypes.multipleInstancesOf(Question.class));
    }

    @Override
    public CompletableFuture<List<QuestionLanguageCoverage>> languageCoverage(TopicIdentifier topicId) {
        return queryGateway.query(
                new QuestionQuery.GetTopicLanguageCoverageQuery(topicId),
                QueryResponseTypes.multipleInstancesOf(QuestionLanguageCoverage.class));
    }

    @Override
    public CompletableFuture<SearchResponse<TopicCard>> topicCards(SearchRequest request) {
        return queryGateway.query(
                new TopicQuery.SearchTopicCardsQuery(request),
                QueryResponseTypes.searchResponseOf(TopicCard.class));
    }

    @Override
    public CompletableFuture<List<TopicCard>> trendingTopicCards(int size) {
        return queryGateway.query(
                new TopicQuery.GetTrendingTopicCardsQuery(size),
                QueryResponseTypes.multipleInstancesOf(TopicCard.class));
    }

    @Override
    public CompletableFuture<List<TopicFacetCount>> topicFacets(SearchRequest request) {
        return queryGateway.query(
                new TopicQuery.GetTopicFacetsQuery(request),
                QueryResponseTypes.multipleInstancesOf(TopicFacetCount.class));
    }

    @Override
    public CompletableFuture<List<EditorQuestion>> editorQuestions(TopicIdentifier topicId, Requester requester) {
        return queryGateway.query(
                new QuestionQuery.GetEditorQuestionsQuery(topicId, requester),
                QueryResponseTypes.multipleInstancesOf(EditorQuestion.class));
    }
}
