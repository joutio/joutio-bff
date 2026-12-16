package com.joutio.bff.catalog.infrastructure.in.declaration.game;

import com.joutio.bff.catalog.domain.declaration.Access;
import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import com.joutio.bff.catalog.infrastructure.in.declaration.game.request.AnswerQuestionRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.game.request.ForfeitGameRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.game.request.GetHeadToHeadRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.game.request.GetPlayerHistoryRequest;
import com.joutio.bff.catalog.infrastructure.in.declaration.game.request.GetTopicCompletionRequest;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.identifier.PlayerIdentifier;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.game.domain.query.HeadToHead;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** La partie en requête vivante et les commandes du duel. */
@Configuration(proxyBeanMethods = false)
@PrimaryAdapter
public class GameCatalog {

    /**
     * La partie, entière à chaque changement. Tout joueur connecté.
     */
    @Bean
    SubscribableQueryDeclaration<Game> game() {
        return SubscribableQueryDeclaration.of("game", key -> new GameQuery.GetGameQuery(new GameIdentifier(key)), Game.class)
                .access(Access.AUTHENTICATED);
    }

    /** Horodatée à réception ; une réponse après l'échéance et sa grâce est refusée par game. */
    @Bean
    CommandDeclaration<AnswerQuestionRequest> answerQuestion() {
        return CommandDeclaration.of("answer-question", AnswerQuestionRequest.class,
                (session, body) -> body.toCommand(session));
    }

    /** Abandon : la partie est perdue par forfait. */
    @Bean
    CommandDeclaration<ForfeitGameRequest> abandonGame() {
        return CommandDeclaration.of("abandon-game", ForfeitGameRequest.class,
                (session, body) -> body.toCommand(session));
    }

    /** Parties en cours du joueur connecté, les plus récentes d'abord ; chacune se suit par {@code game}. */
    @Bean
    QueryDeclaration<QueryDeclaration.NoParams> activeGames() {
        return QueryDeclaration.list("active-games", QueryDeclaration.NoParams.class, Game.class)
                .query((session, _) -> new GameQuery.GetActiveGamesQuery(new PlayerIdentifier(session.userId().value())));
    }

    /** Historique d'un joueur : filtres et tri appliqués par game, la pagination reste exacte. */
    @Bean
    public QueryDeclaration<GetPlayerHistoryRequest> playerGames() {
        return QueryDeclaration.page("player-games", GetPlayerHistoryRequest.class, Game.class)
                .query((_, params) -> params.toQuery());
    }

    /** Bilan des duels terminés de {@code userId} contre {@code against}, compté par game. */
    @Bean
    QueryDeclaration<GetHeadToHeadRequest> headToHead() {
        return QueryDeclaration.one("head-to-head", GetHeadToHeadRequest.class, HeadToHead.class)
                .query((_, params) -> params.toQuery());
    }

    /** Questions distinctes du sujet auxquelles le joueur connecté a répondu. */
    @Bean
    QueryDeclaration<GetTopicCompletionRequest> topicCompletion() {
        return QueryDeclaration.one("topic-completion", GetTopicCompletionRequest.class, Integer.class)
                .query((session, params) -> params.toQuery(session));
    }
}
