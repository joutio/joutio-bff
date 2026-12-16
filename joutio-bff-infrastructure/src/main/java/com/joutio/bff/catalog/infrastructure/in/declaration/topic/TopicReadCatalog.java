package com.joutio.bff.catalog.infrastructure.in.declaration.topic;

import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.BrowseTopicsRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.CountTopicFacetsRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.GetRecommendedTopicsRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.GetReportedQuestionsRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.ListEditorQuestionsRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.ReadTopicLeaderboardRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.ReadTopicRankRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.topic.request.SuggestTopicsAndPlayersRequest;
import com.joutio.bff.leaderboard.domain.port.in.ReadTopicLeaderboardUseCase;
import com.joutio.bff.leaderboard.domain.port.in.ReadTopicRankUseCase;
import com.joutio.bff.leaderboard.domain.query.LeaderboardBoard;
import com.joutio.bff.shared.domain.model.Caller;
import com.joutio.bff.topic.domain.port.in.BrowseTopicsUseCase;
import com.joutio.bff.topic.domain.port.in.CountTopicFacetsUseCase;
import com.joutio.bff.topic.domain.port.in.ListEditorQuestionsUseCase;
import com.joutio.bff.topic.domain.port.in.SuggestTopicsAndPlayersUseCase;
import com.joutio.bff.topic.domain.query.Suggestions;
import com.joutio.bff.topic.domain.query.TopicFacets;
import com.joutio.leaderboard.domain.query.LeaderboardRank;
import com.joutio.player.domain.query.PlayerTopicFollow;
import com.joutio.player.domain.query.RelationQuery;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.query.EditorQuestion;
import com.joutio.theme.domain.query.ReportedQuestion;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicCard;
import com.joutio.theme.domain.query.TopicQuery;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Les lectures ponctuelles des sujets : catalogue publié, listes du joueur, classement, atelier et recherche globale.
 * La fiche se compose côté client (ressources {@code topic}, {@code topic-popularity}, {@code topic-follow},
 * {@code topic-progress}, rang, complétion) ; une liste se lit une fois, chaque élément se suit par sa requête. Les
 * lectures préparées sont des cas d'usage des contextes {@code topic} et {@code leaderboard}.
 */
@Configuration(proxyBeanMethods = false)
@PrimaryAdapter
public class TopicReadCatalog {

    /** Une page du catalogue publié ; {@code TRENDING} se rabat sur les plus joués parmi les sujets suivis. */
    @Bean
    public QueryDeclaration<BrowseTopicsRequest> topics(BrowseTopicsUseCase topics) {
        return QueryDeclaration.page("topics", BrowseTopicsRequest.class, TopicCard.class)
                .prepared((user, params) -> topics.browse(params.toQuery(user)));
    }

    /** « Pour toi » : pour chaque centre d'intérêt, ses sujets publiés les plus suivis, hors exclus. */
    @Bean
    QueryDeclaration<GetRecommendedTopicsRequest> recommendedTopics() {
        return QueryDeclaration.list("recommended-topics", GetRecommendedTopicsRequest.class, TopicCard.class)
                .query((_, params) -> params.toQuery());
    }

    /** Facettes du catalogue, éventuellement restreintes aux sujets suivis. */
    @Bean
    QueryDeclaration<CountTopicFacetsRequest> topicFacets(CountTopicFacetsUseCase facets) {
        return QueryDeclaration.one("topic-facets", CountTopicFacetsRequest.class, TopicFacets.class)
                .prepared((user, params) -> facets.facets(params.toQuery(user)));
    }

    /** Les suivis en cours du joueur connecté ; chacun se suit par {@code topic-follow}. */
    @Bean
    QueryDeclaration<QueryDeclaration.NoParams> followedTopics() {
        return QueryDeclaration.list("followed-topics", QueryDeclaration.NoParams.class, PlayerTopicFollow.class)
                .query((user, _) -> new RelationQuery.GetFollowedTopicsQuery(
                        new com.joutio.player.domain.identifier.PlayerIdentifier(user)));
    }

    /** « Mes sujets » : ceux dont le joueur est membre, brouillons compris ; chacun se suit par {@code topic}. */
    @Bean
    QueryDeclaration<QueryDeclaration.NoParams> myTopics() {
        return QueryDeclaration.list("my-topics", QueryDeclaration.NoParams.class, Topic.class)
                .query((user, _) -> new TopicQuery.GetTopicsByMemberQuery(new PlayerIdentifier(user)));
    }

    /** Rang du joueur connecté dans le classement depuis toujours ; rien s'il n'y figure pas. */
    @Bean
    QueryDeclaration<ReadTopicRankRequest> topicRank(ReadTopicRankUseCase ranks) {
        return QueryDeclaration.one("topic-rank", ReadTopicRankRequest.class, LeaderboardRank.class)
                .prepared((user, params) -> ranks.rank(params.toQuery(user)));
    }

    /** Une page du classement et le rang du joueur connecté, dans la portée demandée. */
    @Bean
    QueryDeclaration<ReadTopicLeaderboardRequest> topicLeaderboard(ReadTopicLeaderboardUseCase leaderboards) {
        return QueryDeclaration.one("topic-leaderboard", ReadTopicLeaderboardRequest.class, LeaderboardBoard.class)
                .prepared((user, params) -> leaderboards.board(params.toQuery(user)));
    }

    /** Les questions signalées d'un sujet, pour son équipe de gestion (theme refuse les autres). */
    @Bean
    QueryDeclaration<GetReportedQuestionsRequest> reportedQuestions() {
        return QueryDeclaration.list("reported-questions", GetReportedQuestionsRequest.class, ReportedQuestion.class)
                .query((user, params) -> params.toQuery(user));
    }

    /** Les questions de l'atelier : toutes pour un gestionnaire, les siennes pour un rédacteur (theme). */
    @Bean
    QueryDeclaration<ListEditorQuestionsRequest> editorQuestions(ListEditorQuestionsUseCase questions) {
        return QueryDeclaration.list("editor-questions", ListEditorQuestionsRequest.class, EditorQuestion.class)
                .prepared((user, params) -> questions.editorQuestions(params.toQuery(Caller.player(user))));
    }

    /** Recherche globale (palette ⌘K) : sujets les plus suivis et joueurs dont le pseudonyme correspond. */
    @Bean
    QueryDeclaration<SuggestTopicsAndPlayersRequest> suggestions(SuggestTopicsAndPlayersUseCase suggestions) {
        return QueryDeclaration.one("suggestions", SuggestTopicsAndPlayersRequest.class, Suggestions.class)
                .prepared((_, params) -> suggestions.suggest(params.toQuery()));
    }
}
