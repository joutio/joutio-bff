package com.joutio.bff.screen.duel;

import com.joutio.bff.screen.shared.DuelPlayer;
import com.joutio.bff.screen.shared.DuelPlayers;
import com.joutio.bff.screen.shared.GameSeats;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.bff.upstream.GameReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.game.domain.identifier.GameIdentifier;
import com.joutio.game.domain.query.Game;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.query.TopicCard;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Lit l'arène d'un duel : la partie, puis sa carte de sujet, la langue du lecteur et les deux joueurs, enfin les sujets
 * de leurs titres.
 */
@Service
public class DuelService {

    private final GameReads games;
    private final PlayerReads players;
    private final TopicReads topics;
    private final DuelPlayers duelPlayers;

    public DuelService(GameReads games, PlayerReads players, TopicReads topics, DuelPlayers duelPlayers) {
        this.games = games;
        this.players = players;
        this.topics = topics;
        this.duelPlayers = duelPlayers;
    }

    /**
     * Une partie tout juste créée est attendue le temps de sa projection ; inconnue au-delà, ou que le lecteur ne joue
     * pas, elle est refusée ({@code urn:joutio:game:notFound}).
     */
    public CompletableFuture<DuelScreen> screen(UserIdentifier readerId, GameIdentifier gameId) {
        return games.projectedGame(gameId).thenCompose(game -> {
            GameSeats seats = GameSeats.required(game, gameId, readerId);
            return screenOf(readerId, game, seats);
        });
    }

    private CompletableFuture<DuelScreen> screenOf(UserIdentifier readerId, Game game, GameSeats seats) {
        CompletableFuture<TopicCard> card = topics.card(game.topicId().value());
        CompletableFuture<PlayerSettings> settings = players.settings(readerId);
        CompletableFuture<Map<String, DuelPlayer>> seated = duelPlayers.players(seats.playerIds(), seats.botIds());
        return CompletableFuture.allOf(card, settings, seated).thenCompose(_ -> {
            Language language = settings.join().language();
            return topics.cardsByIds(DuelScreen.titleTopicIds(seated.join().values()))
                    .thenApply(titleCards -> DuelScreen.of(game, seats, TopicItem.of(card.join(), language),
                            seated.join(), TopicItem.byId(titleCards, language), language));
        });
    }
}
