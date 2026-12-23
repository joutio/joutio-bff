package com.joutio.bff.screen.shell;

import com.joutio.bff.screen.shared.ChallengeSearches;
import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.bff.screen.shared.PlayerRooms;
import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.bff.upstream.GameReads;
import com.joutio.bff.upstream.MatchmakingReads;
import com.joutio.bff.upstream.NotificationReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.game.domain.query.Game;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.matchmaking.domain.query.Challenge;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.notification.domain.query.NotificationInbox;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.query.TopicCard;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Lit la coque : la boîte, le nombre de défis reçus en attente, la revanche reçue la plus récente, les salles et les
 * parties en cours du joueur en parallèle, puis, seulement s'il y a une revanche à proposer ou une partie à rejoindre,
 * les profils et les cartes de sujet qu'elles montrent et la langue du joueur.
 */
@Service
public class ShellService {

    private final NotificationReads notifications;
    private final MatchmakingReads matchmaking;
    private final GameReads games;
    private final PlayerReads players;
    private final TopicReads topics;

    public ShellService(NotificationReads notifications, MatchmakingReads matchmaking, GameReads games,
                        PlayerReads players, TopicReads topics) {
        this.notifications = notifications;
        this.matchmaking = matchmaking;
        this.games = games;
        this.players = players;
        this.topics = topics;
    }

    public CompletableFuture<ShellScreen> screen(UserIdentifier playerId) {
        CompletableFuture<NotificationInbox> inbox = notifications.inbox(playerId);
        CompletableFuture<SearchResponse<Challenge>> received =
                matchmaking.challenges(ChallengeSearches.received(playerId, ScreenPages.of(0, 1)));
        CompletableFuture<SearchResponse<Challenge>> rematches =
                matchmaking.challenges(ChallengeSearches.latestRematch(playerId));
        CompletableFuture<List<Room>> rooms = matchmaking.rooms(playerId);
        CompletableFuture<List<Game>> active = games.activeGames(playerId);
        return CompletableFuture.allOf(inbox, received, rematches, rooms, active).thenCompose(_ -> {
            Challenge rematch = rematches.join().content().stream().findFirst().orElse(null);
            return shown(playerId, rematch, active.join()).thenApply(shown -> ShellScreen.of(
                    playerId,
                    inbox.join(),
                    received.join().totalElements(),
                    PlayerRooms.of(playerId, rooms.join()),
                    rematch,
                    active.join(),
                    shown.players(),
                    shown.topics()));
        });
    }

    /** Les joueurs et les sujets que montrent la revanche et les parties en cours ; rien à lire sans elles. */
    private CompletableFuture<Shown> shown(UserIdentifier playerId, @Nullable Challenge rematch, List<Game> active) {
        if (rematch == null && active.isEmpty()) {
            return CompletableFuture.completedFuture(new Shown(Map.of(), Map.of()));
        }
        CompletableFuture<List<PlayerProfile>> profiles =
                players.profiles(ShellScreen.playerIds(playerId, rematch, active));
        CompletableFuture<List<TopicCard>> cards = topics.cardsByIds(ShellScreen.topicIds(rematch, active));
        CompletableFuture<PlayerSettings> settings = players.settings(playerId);
        return CompletableFuture.allOf(profiles, cards, settings).thenApply(_ -> new Shown(
                PlayerCard.byId(profiles.join()),
                TopicItem.byId(cards.join(), settings.join().language())));
    }

    /** Les joueurs et les sujets que la coque montre. */
    private record Shown(Map<String, PlayerCard> players, Map<String, TopicItem> topics) {
    }
}
