package com.joutio.bff.infrastructure.catalog;

import com.joutio.bff.application.Searches;
import com.joutio.bff.application.command.Command;
import com.joutio.bff.application.query.Access;
import com.joutio.bff.application.query.Query;
import com.joutio.bff.application.query.Read;
import com.joutio.game.domain.command.GameCommand;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.identifier.PlayerIdentifier;
import com.joutio.game.domain.identifier.RoundIdentifier;
import com.joutio.game.domain.model.Choice;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.GameOutcome;
import com.joutio.game.domain.query.GameQuery;
import com.joutio.game.domain.query.HeadToHead;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** La partie en requête vivante et les commandes du duel. */
@Configuration(proxyBeanMethods = false)
public class GameCatalog {

    /**
     * Réponse à la manche {@code round} (1 à 7) : la manche rend le renvoi sûr, une réponse rejouée après une coupure ne
     * tombe pas sur la manche suivante. {@code clientElapsedMs}, temps de réflexion mesuré par le client depuis
     * l'affichage des réponses, est borné par game avec l'heure de réception ; absent, le temps serveur fait foi.
     */
    public record AnswerRequest(@NotBlank String gameId, @NotNull @Min(1) @Max(7) Integer round,
                                @NotNull Choice choice, @Nullable @Min(0) Long clientElapsedMs) {
    }

    /** Corps des commandes d'une partie. */
    public record GameRequest(@NotBlank String gameId) {
    }

    /**
     * La partie, entière à chaque changement. Tout joueur connecté.
     */
    @Bean
    Query<Game> game() {
        return Query.of("game", key -> new GameQuery.GetGameQuery(new GameIdentifier(key)), Game.class, Game::version)
                .access(Access.AUTHENTICATED);
    }

    /** Horodatée à réception ; une réponse après l'échéance et sa grâce est refusée par game. */
    @Bean
    Command<AnswerRequest> answerQuestion() {
        return Command.of("answer-question", AnswerRequest.class,
                (user, body) -> new GameCommand.AnswerQuestionCommand(
                        new GameIdentifier(body.gameId()),
                        new PlayerIdentifier(user),
                        RoundIdentifier.values()[body.round() - 1],
                        body.choice(),
                        Instant.now(),
                        body.clientElapsedMs()));
    }

    /** Abandon : la partie est perdue par forfait. */
    @Bean
    Command<GameRequest> abandonGame() {
        return Command.of("abandon-game", GameRequest.class,
                (user, body) -> new GameCommand.ForfeitGameCommand(
                        new GameIdentifier(body.gameId()),
                        new PlayerIdentifier(user)));
    }

    /** Tri de l'historique d'un joueur. */
    public enum GameHistorySort {
        /** Les plus récentes d'abord. */
        RECENT,
        /** Les plus anciennes d'abord. */
        OLDEST,
        /** Les meilleurs scores du joueur d'abord. */
        SCORE
    }

    /** Historique d'un joueur : filtres et tri appliqués par game, la pagination reste exacte. */
    public record PlayerGamesParams(@NotBlank String userId,
                                    @Nullable String topicId,
                                    @Nullable String opponentId,
                                    @Nullable PlayerType opponentType,
                                    @Nullable GameOutcome outcome,
                                    @Nullable GameHistorySort sort,
                                    @Nullable @Min(0) Integer page,
                                    @Nullable @Min(1) @Max(100) Integer size) {

        public PlayerGamesParams {
            sort = Objects.requireNonNullElse(sort, GameHistorySort.RECENT);
            page = Objects.requireNonNullElse(page, 0);
            size = Objects.requireNonNullElse(size, 20);
        }
    }

    public record HeadToHeadParams(@NotBlank String userId, @NotBlank String against) {
    }

    public record TopicCompletionParams(@NotBlank String topicId) {
    }

    /** Parties en cours du joueur connecté, les plus récentes d'abord ; chacune se suit par {@code game}. */
    @Bean
    Read<Read.NoParams> activeGames() {
        return Read.list("active-games", Read.NoParams.class, Game.class)
                .query((user, _) -> new GameQuery.GetActiveGamesQuery(new PlayerIdentifier(user)));
    }

    @Bean
    Read<PlayerGamesParams> playerGames() {
        return Read.page("player-games", PlayerGamesParams.class, Game.class)
                .query((_, params) -> {
                    List<FilterRequest> filters = new ArrayList<>();
                    if (params.topicId() != null) {
                        filters.add(Searches.equalTo("topicId", params.topicId()));
                    }
                    if (params.opponentId() != null) {
                        filters.add(Searches.equalTo("opponentId", params.opponentId()));
                    }
                    if (params.opponentType() != null) {
                        filters.add(Searches.equalTo("opponentType", params.opponentType().name()));
                    }
                    if (params.outcome() != null) {
                        filters.add(Searches.equalTo("outcome", params.outcome().name()));
                    }
                SortRequest order = switch (params.sort()) {
                    case RECENT -> Searches.descending("createdAt");
                    case OLDEST -> Searches.ascending("createdAt");
                    case SCORE -> Searches.descending("score");
                };
                    return new GameQuery.GetPlayerHistoryQuery(
                            new PlayerIdentifier(params.userId()),
                            Searches.of(filters, order, params.page(), params.size()));
                });
    }

    /** Bilan des duels terminés de {@code userId} contre {@code against}, compté par game. */
    @Bean
    Read<HeadToHeadParams> headToHead() {
        return Read.one("head-to-head", HeadToHeadParams.class, HeadToHead.class)
                .query((_, params) -> new GameQuery.GetHeadToHeadQuery(
                        new PlayerIdentifier(params.userId()),
                        new PlayerIdentifier(params.against())));
    }

    /** Questions distinctes du sujet auxquelles le joueur connecté a répondu. */
    @Bean
    Read<TopicCompletionParams> topicCompletion() {
        return Read.one("topic-completion", TopicCompletionParams.class, Integer.class)
                .query((user, params) -> new GameQuery.GetTopicCompletionQuery(
                        new PlayerIdentifier(user),
                        new com.joutio.game.domain.identifier.TopicIdentifier(params.topicId())));
    }
}
