package com.joutio.bff.screen.shared;

import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.ProgressionReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.game.domain.identifier.PlayerIdentifier;
import com.joutio.game.domain.query.Game;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.progression.domain.query.GameXp;
import com.joutio.theme.domain.query.TopicCard;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lit les lignes d'un historique vu d'un joueur : les sujets, les adversaires et ce que chaque partie lui a rapporté,
 * chacun en un lot, en parallèle.
 */
@Component
public class MatchRows {

    private final PlayerReads players;
    private final ProgressionReads progression;
    private final TopicReads topics;

    public MatchRows(PlayerReads players, ProgressionReads progression, TopicReads topics) {
        this.players = players;
        this.progression = progression;
        this.topics = topics;
    }

    /** Les lignes de ces parties de {@code viewerId}, dans leur ordre. */
    public CompletableFuture<List<MatchItem>> of(List<Game> games, UserIdentifier viewerId, Language language) {
        PlayerIdentifier viewer = new PlayerIdentifier(viewerId.value());
        List<String> topicIds = games.stream().map(game -> game.topicId().value()).toList();
        List<String> opponentIds = games.stream()
                .map(game -> MatchItem.opponentOf(game, viewer).playerId().value())
                .toList();
        List<String> gameIds = games.stream().map(game -> game.gameId().value()).toList();
        CompletableFuture<List<TopicCard>> cards = topics.cardsByIds(topicIds);
        CompletableFuture<List<PlayerProfile>> profiles = players.profiles(opponentIds);
        CompletableFuture<List<GameXp>> rewards = progression.gamesXp(viewerId, gameIds);
        return CompletableFuture.allOf(cards, profiles, rewards).thenApply(_ -> {
            Map<String, TopicItem> topicsById = TopicItem.byId(cards.join(), language);
            Map<String, PlayerCard> opponents = PlayerCard.byId(profiles.join());
            Map<String, GameXp> rewardsByGame = rewards.join().stream()
                    .collect(Collectors.toUnmodifiableMap(reward -> reward.gameId().value(), Function.identity()));
            return games.stream()
                    .map(game -> MatchItem.of(
                            game,
                            viewer,
                            topicsById.get(game.topicId().value()),
                            opponents.get(MatchItem.opponentOf(game, viewer).playerId().value()),
                            rewardsByGame.get(game.gameId().value())))
                    .toList();
        });
    }
}
