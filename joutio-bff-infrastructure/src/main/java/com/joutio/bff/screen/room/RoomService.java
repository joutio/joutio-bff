package com.joutio.bff.screen.room;

import com.joutio.bff.screen.shared.DuelPlayerCard;
import com.joutio.bff.screen.shared.DuelPlayers;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.bff.upstream.MatchmakingReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.matchmaking.domain.exception.RoomProblems;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.query.TopicCard;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Lit l'écran d'un salon : la salle, puis sa carte de sujet, la langue du lecteur et ses joueurs en parallèle. Tout
 * joueur connecté le lit : le lien de partage ouvre un salon partagé au premier venu.
 */
@Service
public class RoomService {

    private final MatchmakingReads matchmaking;
    private final PlayerReads players;
    private final TopicReads topics;
    private final DuelPlayers duelPlayers;

    public RoomService(MatchmakingReads matchmaking, PlayerReads players, TopicReads topics, DuelPlayers duelPlayers) {
        this.matchmaking = matchmaking;
        this.players = players;
        this.topics = topics;
        this.duelPlayers = duelPlayers;
    }

    /**
     * Une salle tout juste créée est attendue le temps de sa projection ; inconnue au-delà, ou purgée, elle est refusée
     * ({@code urn:joutio:room:notFound}).
     */
    public CompletableFuture<RoomScreen> screen(UserIdentifier readerId, RoomIdentifier roomId) {
        return matchmaking.projectedRoom(roomId).thenCompose(room -> {
            if (room == null) {
                throw new RoomProblems.RoomNotFoundProblem(roomId);
            }
            return screenOf(readerId, room);
        });
    }

    private CompletableFuture<RoomScreen> screenOf(UserIdentifier readerId, Room room) {
        CompletableFuture<TopicCard> card = topics.card(room.topicId().value());
        CompletableFuture<PlayerSettings> settings = players.settings(readerId);
        CompletableFuture<Map<String, DuelPlayerCard>> cards =
                duelPlayers.cards(RoomScreen.playerIds(room), RoomScreen.botIds(room));
        return CompletableFuture.allOf(card, settings, cards).thenApply(_ -> RoomScreen.of(
                room, TopicItem.of(card.join(), settings.join().language()), cards.join()));
    }
}
