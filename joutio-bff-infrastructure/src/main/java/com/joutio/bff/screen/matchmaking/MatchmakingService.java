package com.joutio.bff.screen.matchmaking;

import com.joutio.bff.screen.shared.DuelPlayerCard;
import com.joutio.bff.screen.shared.DuelPlayers;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.bff.upstream.MatchmakingReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.matchmaking.domain.exception.MatchmakingProblems;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.query.Matchmaking;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.query.TopicCard;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Lit l'écran d'une recherche : la recherche, puis sa carte de sujet, la langue du joueur et l'adversaire trouvé. */
@Service
public class MatchmakingService {

    private final MatchmakingReads matchmaking;
    private final PlayerReads players;
    private final TopicReads topics;
    private final DuelPlayers duelPlayers;

    public MatchmakingService(MatchmakingReads matchmaking, PlayerReads players, TopicReads topics,
                              DuelPlayers duelPlayers) {
        this.matchmaking = matchmaking;
        this.players = players;
        this.topics = topics;
        this.duelPlayers = duelPlayers;
    }

    /**
     * Une recherche tout juste lancée est attendue le temps de sa projection ; inconnue au-delà, purgée, ou celle d'un
     * autre joueur, elle est refusée ({@code urn:joutio:matchmaking:notFound}).
     */
    public CompletableFuture<MatchmakingScreen> screen(UserIdentifier readerId, MatchmakingIdentifier matchmakingId) {
        return matchmaking.projectedMatchmaking(matchmakingId).thenCompose(search -> {
            if (search == null || !MatchmakingScreen.shownTo(search, readerId)) {
                throw new MatchmakingProblems.MatchmakingNotFoundProblem(matchmakingId);
            }
            return screenOf(readerId, search);
        });
    }

    private CompletableFuture<MatchmakingScreen> screenOf(UserIdentifier readerId, Matchmaking search) {
        CompletableFuture<TopicCard> card = topics.card(search.topicId().value());
        CompletableFuture<PlayerSettings> settings = players.settings(readerId);
        CompletableFuture<Map<String, DuelPlayerCard>> cards =
                duelPlayers.cards(MatchmakingScreen.opponentIds(search), Set.of());
        return CompletableFuture.allOf(card, settings, cards).thenApply(_ -> MatchmakingScreen.of(
                search, TopicItem.of(card.join(), settings.join().language()), cards.join()));
    }
}
