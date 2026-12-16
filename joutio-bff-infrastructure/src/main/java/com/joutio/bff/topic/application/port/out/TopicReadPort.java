package com.joutio.bff.topic.application.port.out;

import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.QuestionIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.Requester;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.Question;
import com.joutio.theme.domain.query.QuestionLanguageCoverage;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicCard;
import com.joutio.theme.domain.query.TopicFacetCount;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Sujets et questions, tels que theme les sert ; {@code null} pour une ressource inconnue. */
@SecondaryPort
public interface TopicReadPort {

    CompletableFuture<Topic> topic(TopicIdentifier topicId);

    CompletableFuture<Question> question(QuestionIdentifier questionId);

    /** Le nombre de sujets publiés du créateur. */
    CompletableFuture<Long> publishedTopicCount(PlayerIdentifier creatorId);

    CompletableFuture<List<Question>> questionsOf(TopicIdentifier topicId);

    /** Les questions approuvées du sujet, comptées par combinaison de langues. */
    CompletableFuture<List<QuestionLanguageCoverage>> languageCoverage(TopicIdentifier topicId);

    /** Une page de cartes de sujets, selon les filtres et le tri de la recherche. */
    CompletableFuture<SearchResponse<TopicCard>> topicCards(SearchRequest request);

    /** Les sujets « En ce moment », au plus {@code size}. */
    CompletableFuture<List<TopicCard>> trendingTopicCards(int size);

    /** Le nombre de sujets par catégorie, selon les filtres de la recherche. */
    CompletableFuture<List<TopicFacetCount>> topicFacets(SearchRequest request);

    /** Les questions de l'atelier d'un sujet que le demandeur peut voir (theme juge ses droits). */
    CompletableFuture<List<EditorQuestion>> editorQuestions(TopicIdentifier topicId, Requester requester);
}
